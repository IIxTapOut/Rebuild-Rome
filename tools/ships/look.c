/* Helper of shipyard.py: light that reaches every corner (ambient occlusion), and pictures of a mesh without the game.
   gcc -O3 -march=native -ffast-math -shared -fPIC look.c -o look.so -lm */
#include <math.h>
#include <stdlib.h>
#include <string.h>
typedef struct { float x, y, z; } V;
static V sub(V a, V b) { V r = {a.x - b.x, a.y - b.y, a.z - b.z}; return r; }
static V cross(V a, V b) { V r = {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x}; return r; }
static float dot(V a, V b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
static int hit(V o, V d, const V *t, float far) {
    V e1 = sub(t[1], t[0]), e2 = sub(t[2], t[0]), p = cross(d, e2);
    float det = dot(e1, p);
    if (fabsf(det) < 1e-7f) return 0;
    float inv = 1 / det;
    V s = sub(o, t[0]);
    float u = dot(s, p) * inv;
    if (u < 0 || u > 1) return 0;
    V q = cross(s, e1);
    float v = dot(d, q) * inv;
    if (v < 0 || u + v > 1) return 0;
    float k = dot(e2, q) * inv;
    return k > 0.01f && k < far;
}
/* tris: n * 9 floats; pts, nor: m * 3; out: m, share of the sky and the sides that is free */
void shade(const float *tris, int n, const float *pts, const float *nor, int m, int rays, float far, float *out) {
    const V *T = (const V *)tris;
    float (*box)[6] = malloc(sizeof(float) * 6 * n);
    for (int i = 0; i < n; i++) {
        const V *t = T + 3 * i;
        box[i][0] = fminf(t[0].x, fminf(t[1].x, t[2].x)); box[i][1] = fmaxf(t[0].x, fmaxf(t[1].x, t[2].x));
        box[i][2] = fminf(t[0].y, fminf(t[1].y, t[2].y)); box[i][3] = fmaxf(t[0].y, fmaxf(t[1].y, t[2].y));
        box[i][4] = fminf(t[0].z, fminf(t[1].z, t[2].z)); box[i][5] = fmaxf(t[0].z, fmaxf(t[1].z, t[2].z));
    }
    int *near_ = malloc(sizeof(int) * n);
    for (int k = 0; k < m; k++) {
        V p = {pts[3 * k], pts[3 * k + 1], pts[3 * k + 2]}, w = {nor[3 * k], nor[3 * k + 1], nor[3 * k + 2]};
        V o = {p.x + 0.03f * w.x, p.y + 0.03f * w.y, p.z + 0.03f * w.z};
        int c = 0;
        for (int i = 0; i < n; i++) if (box[i][0] < o.x + far && box[i][1] > o.x - far && box[i][2] < o.y + far && box[i][3] > o.y - far && box[i][4] < o.z + far && box[i][5] > o.z - far) near_[c++] = i;
        float open = 0, all = 0;
        for (int r = 0; r < rays; r++) {
            float a = 2.39996f * r, h = 1 - 2 * (r + 0.5f) / rays, q = sqrtf(1 - h * h);
            V d = {q * cosf(a), h, q * sinf(a)};
            float f = dot(d, w);
            if (f <= 0.02f) continue;
            all += f;
            int stop = 0;
            for (int i = 0; i < c && !stop; i++) stop = hit(o, d, T + 3 * near_[i], far);
            if (!stop) open += f;
        }
        out[k] = all > 0 ? open / all : 1;
    }
    free(box); free(near_);
}
/* quads: n * 4 * 6 floats (x y z u v light), tex: th * tw * 4 bytes, img: h * w * 3 bytes, already painted with the background; cam: eye(3) target(3) fov */
void draw(const float *q, int n, const unsigned char *tex, int tw, int th, unsigned char *img, int w, int h, const float *cam, float water, float *depth) {
    V eye = {cam[0], cam[1], cam[2]}, to = {cam[3], cam[4], cam[5]}, f = sub(to, eye);
    float l = sqrtf(dot(f, f)); f.x /= l; f.y /= l; f.z /= l;
    V up = {0, 1, 0}, r = cross(f, up); l = sqrtf(dot(r, r)); r.x /= l; r.y /= l; r.z /= l;
    V u = cross(r, f);
    float s = h / (2 * tanf(cam[6] * 3.14159f / 360));
    for (int i = 0; i < w * h; i++) depth[i] = 1e9f;
    for (int i = 0; i < n; i++) {
        const float *c = q + 24 * i;
        V a = {c[0], c[1], c[2]}, b = {c[6], c[7], c[8]}, d = {c[12], c[13], c[14]}, e = {c[18], c[19], c[20]}, nn = cross(sub(d, a), sub(e, b));
        float nl = sqrtf(dot(nn, nn)) + 1e-9f;
        nn.x /= nl; nn.y /= nl; nn.z /= nl;
        if (dot(nn, sub(eye, a)) <= 0) continue;                       /* turned away */
        float sun = 0.62f + 0.38f * fmaxf(0, 0.45f * nn.x + 0.75f * nn.y + 0.48f * nn.z) + 0.06f * nn.y;
        float px[4], py[4], pz[4]; int bad = 0;
        for (int k = 0; k < 4; k++) {
            V p = {c[6 * k], c[6 * k + 1], c[6 * k + 2]}, g = sub(p, eye);
            pz[k] = dot(g, f); if (pz[k] < 0.05f) bad = 1;
            px[k] = w / 2.0f + s * dot(g, r) / pz[k]; py[k] = h / 2.0f - s * dot(g, u) / pz[k];
        }
        if (bad) continue;
        int ids[2][3] = {{0, 1, 2}, {0, 2, 3}};
        for (int t = 0; t < 2; t++) {
            int A = ids[t][0], B = ids[t][1], C = ids[t][2];
            float ar = (px[B] - px[A]) * (py[C] - py[A]) - (px[C] - px[A]) * (py[B] - py[A]);
            if (fabsf(ar) < 1e-6f) continue;
            int x0 = fmaxf(0, floorf(fminf(px[A], fminf(px[B], px[C])))), x1 = fminf(w - 1, ceilf(fmaxf(px[A], fmaxf(px[B], px[C]))));
            int y0 = fmaxf(0, floorf(fminf(py[A], fminf(py[B], py[C])))), y1 = fminf(h - 1, ceilf(fmaxf(py[A], fmaxf(py[B], py[C]))));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                float X = x + 0.5f, Y = y + 0.5f;
                float wb = ((X - px[A]) * (py[C] - py[A]) - (px[C] - px[A]) * (Y - py[A])) / ar, wc = ((px[B] - px[A]) * (Y - py[A]) - (X - px[A]) * (py[B] - py[A])) / ar, wa = 1 - wb - wc;
                if (wa < -1e-4f || wb < -1e-4f || wc < -1e-4f) continue;
                float iz = wa / pz[A] + wb / pz[B] + wc / pz[C], z = 1 / iz;
                if (z >= depth[y * w + x]) continue;
                #define IN(o) ((wa * c[6 * A + o] / pz[A] + wb * c[6 * B + o] / pz[B] + wc * c[6 * C + o] / pz[C]) * z)
                int tx = (int)floorf(IN(3)), ty = (int)floorf(IN(4));
                tx = tx < 0 ? 0 : tx >= tw ? tw - 1 : tx; ty = ty < 0 ? 0 : ty >= th ? th - 1 : ty;
                const unsigned char *p = tex + 4 * (ty * tw + tx);
                if (p[3] < 100) continue;
                float li = IN(5) * sun, wy = IN(1);
                depth[y * w + x] = z;
                for (int k = 0; k < 3; k++) {
                    float v = p[k] * li;
                    if (wy < water) v = v * 0.35f + (k == 0 ? 25 : k == 1 ? 60 : 105) * 0.65f;       /* under water */
                    img[3 * (y * w + x) + k] = v > 255 ? 255 : v;
                }
            }
        }
    }
}
