/* The two sound sources of the music that are too slow for Python: a plucked string and a tone built from its harmonics.
 * Built and loaded by band.py (gcc -O3 -march=native -ffast-math -shared -fPIC). */
#include <math.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

static float white(uint32_t *s) { *s ^= *s << 13; *s ^= *s >> 17; *s ^= *s << 5; return (float) (*s) * (2.0f / 4294967296.0f) - 1.0f; }

/* A string: a loop as long as one period that loses a little at every turn, the high partials more than the low ones.
 * hard: how pointed the pluck is (0..1), damp: how fast the high partials go (0..1), pos: where it is plucked, bend: pitch at the start in semitones, gone after bendt seconds. */
void pluck(float *out, int n, float sr, float f0, float t60, float hard, float damp, float pos, float bend, float bendt, float noise, uint32_t seed) {
    float period = sr / f0;
    int size = (int) (period * 1.3f) + 16, w = 0;
    float *d = calloc(size, sizeof(float)), *x = calloc(size, sizeof(float));
    int L = (int) period;
    uint32_t s = seed * 2654435761u + 77u;
    /* the pluck: a rounded pulse with a little scratch in it */
    float width = 0.06f + 0.5f * (1 - hard), lp = 0, k = 0.12f + 0.8f * hard, mean = 0;
    for (int i = 0; i < L; i++) {
        float t = (float) i / L, p = t < width ? sinf((float) M_PI * t / width) : 0;
        lp += k * (white(&s) - lp);
        x[i] = p * (1 - noise) + lp * noise * 1.6f;
        mean += x[i];
    }
    mean /= L;
    int c = (int) (pos * L);
    for (int i = 0; i < L; i++) { float a = x[i] - mean, b = x[(i - c + L) % L] - mean; d[i] = a - b * 0.9f; }
    w = L % size;
    float S = 0.5f * damp, om = 2 * (float) M_PI * f0 / sr;
    float mag = sqrtf((1 - S) * (1 - S) + S * S + 2 * S * (1 - S) * cosf(om));
    float g = powf(10, -3 / (f0 * t60)) / mag;
    if (g > 0.99985f) g = 0.99985f;
    float pd = atan2f(S * sinf(om), (1 - S) + S * cosf(om)) / om, last = 0;
    for (int i = 0; i < n; i++) {
        float per = period;
        if (bend != 0) per = period * powf(2, -bend / 12 * expf(-i / (sr * bendt)));
        float D = per - pd; int I = (int) D - 1; float u = D - I;                      /* 1 <= u < 2, four point Lagrange */
        int r = w - I; while (r < 0) r += size;
        #define AT(q) d[((r - (q)) % size + size) % size]
        float y = AT(0) * (-(u - 1) * (u - 2) * (u - 3) / 6) + AT(1) * (u * (u - 2) * (u - 3) / 2) + AT(2) * (-u * (u - 1) * (u - 3) / 2) + AT(3) * (u * (u - 1) * (u - 2) / 6);
        float v = g * ((1 - S) * y + S * last); last = y;
        d[w] = v; w = (w + 1) % size;
        out[i] += v;
    }
    free(d); free(x);
}

#define TS 4096
static float sine[TS + 1]; static int ready;

/* A held tone: H harmonics of a moving pitch. spec: strength of each harmonic, amp/bright per sample, body: gain every 25 Hz (resonances of pipe, wood or mouth),
 * mf/mg: a second resonance that wanders (throat singing, jaw harp), mb its width. bright 1 keeps the spectrum, less takes the high harmonics away. */
void tone(float *out, int n, float sr, const float *f0, const float *amp, const float *bright, const float *spec, int H, float tilt, const float *body, int B, const float *mf, float mg, float mb, float phase) {
    if (!ready) { for (int i = 0; i <= TS; i++) sine[i] = sinf(2 * (float) M_PI * i / TS); ready = 1; }
    float *cur = calloc(H, sizeof(float)), *next = calloc(H, sizeof(float)); double ph = phase;
    const int K = 64;
    for (int a = 0; a < n; a += K) {
        int m = n - a < K ? n - a : K, e = a + m - 1; float f = f0[e], A = amp[e], b = bright[e]; int top = 0;
        for (int h = 0; h < H; h++) {
            float hf = f * (h + 1), v = 0;
            if (hf < sr * 0.45f && hf < 15500) {
                float q = hf / 25; int i = (int) q; float r = i + 1 < B ? body[i] + (body[i + 1] - body[i]) * (q - i) : 0;
                if (mf) { float z = (hf - mf[e]) / mb; r *= 0.35f; r += mg * expf(-0.5f * z * z) ; }
                v = A * spec[h] * r * expf(-tilt * (1 - b) * h);
            }
            next[h] = v; if (v > 1e-6f || cur[h] > 1e-6f) top = h + 1;
        }
        if (A > 1e-6f || top) for (int i = 0; i < m; i++) {
            ph += f0[a + i] / sr; if (ph >= 4096) ph -= 4096;
            float u = (i + 1.0f) / m, s = 0, p = (float) (ph - floor(ph));
            for (int h = 0; h < top; h++) {
                float x = p * (h + 1); x = (x - (int) x) * TS; int j = (int) x;
                s += (cur[h] + (next[h] - cur[h]) * u) * (sine[j] + (sine[j + 1] - sine[j]) * (x - j));
            }
            out[a + i] += s;
        } else for (int i = 0; i < m; i++) ph += f0[a + i] / sr;
        float *t = cur; cur = next; next = t;
    }
    free(cur); free(next);
}
