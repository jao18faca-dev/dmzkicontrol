package com.dmzkicontrol.client.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Canal de um osso (rotacao, posicao ou escala) lido do .animation.json como o GeckoLib le: quadros com
 * "pre"/"post", curva linear, "catmullrom" ou "step", e formula Molang calculada no tempo do clipe.
 */
final class Track {
    static final byte LINEAR = 0, CATMULL = 1, STEP = 2;

    final float[] time;
    /** Valor de saida (post) e de chegada (pre) de cada quadro; formula, se houver, por eixo. */
    private final float[][] post, pre;
    private final Molang.Expr[][] postX, preX;
    private final byte[] mode;

    private Track(List<Object[]> k) {
        int n = k.size();
        time = new float[n];
        post = new float[n][];
        pre = new float[n][];
        postX = new Molang.Expr[n][];
        preX = new Molang.Expr[n][];
        mode = new byte[n];
        for (int i = 0; i < n; i++) {
            Object[] o = k.get(i);
            time[i] = (float) o[0];
            post[i] = (float[]) o[1];
            postX[i] = (Molang.Expr[]) o[2];
            pre[i] = (float[]) o[3];
            preX[i] = (Molang.Expr[]) o[4];
            mode[i] = (byte) o[5];
        }
    }

    float last() {
        return time[time.length - 1];
    }

    float[] sample(double t) {
        int n = time.length;
        if (n == 1 || t <= time[0]) return val(0, true, t);
        if (t >= time[n - 1]) return val(n - 1, true, t);
        int b = 1;
        while (time[b] < t) b++;
        int a = b - 1;
        float[] p1 = val(a, true, t), p2 = val(b, false, t);
        if (mode[a] == STEP) return p1;
        float u = (float) ((t - time[a]) / Math.max(1e-4, time[b] - time[a]));
        if (mode[a] == CATMULL || mode[b] == CATMULL) {
            float[] p0 = a > 0 ? val(a - 1, true, t) : p1;
            float[] p3 = b < n - 1 ? val(b + 1, false, t) : p2;
            float[] r = new float[3];
            float u2 = u * u, u3 = u2 * u;
            for (int j = 0; j < 3; j++)
                r[j] = 0.5f * (2 * p1[j] + (-p0[j] + p2[j]) * u + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * u2
                        + (-p0[j] + 3 * p1[j] - 3 * p2[j] + p3[j]) * u3);
            return r;
        }
        return new float[]{p1[0] + (p2[0] - p1[0]) * u, p1[1] + (p2[1] - p1[1]) * u, p1[2] + (p2[2] - p1[2]) * u};
    }

    private float[] val(int i, boolean out, double t) {
        float[] v = out ? post[i] : pre[i];
        Molang.Expr[] x = out ? postX[i] : preX[i];
        if (x == null) return v;
        float[] r = v.clone();
        for (int j = 0; j < 3; j++) if (x[j] != null) r[j] = (float) x[j].eval(t);
        return r;
    }

    // ------------------------------------------------------------------ leitura

    /** Le um canal; null se nao tiver quadro valido. */
    static Track read(JsonElement frames) {
        List<Object[]> keys = new ArrayList<>();
        JsonArray still = vec(frames);
        if (still != null) {
            Object[] v = vector(still);
            if (v != null) keys.add(new Object[]{0f, v[0], v[1], v[0], v[1], LINEAR});
        } else if (frames.isJsonObject()) {
            for (Map.Entry<String, JsonElement> k : frames.getAsJsonObject().entrySet()) {
                float time;
                try {
                    time = Float.parseFloat(k.getKey());
                } catch (NumberFormatException ex) {
                    continue;
                }
                JsonElement v = k.getValue();
                byte mode = LINEAR;
                Object[] po = null, pr = null;
                JsonArray arr = vec(v);
                if (arr != null) po = vector(arr);
                else if (v.isJsonObject()) {
                    JsonObject o = v.getAsJsonObject();
                    if (o.has("lerp_mode")) {
                        String m = o.get("lerp_mode").getAsString();
                        mode = "catmullrom".equals(m) ? CATMULL : "step".equals(m) ? STEP : LINEAR;
                    }
                    if (o.has("post")) po = vector(vec(o.get("post")));
                    if (o.has("pre")) pr = vector(vec(o.get("pre")));
                    if (po == null) po = pr;
                }
                if (po == null) continue;
                if (pr == null) pr = po;
                keys.add(new Object[]{time, po[0], po[1], pr[0], pr[1], mode});
            }
        }
        if (keys.isEmpty()) return null;
        keys.sort((p, q) -> Float.compare((float) p[0], (float) q[0]));
        return new Track(keys);
    }

    private static JsonArray vec(JsonElement v) {
        if (v == null) return null;
        if (v.isJsonArray()) return v.getAsJsonArray();
        if (v.isJsonPrimitive()) {
            JsonArray one = new JsonArray();
            one.add(v);
            return one;
        }
        if (v.isJsonObject() && v.getAsJsonObject().has("vector") && v.getAsJsonObject().get("vector").isJsonArray())
            return v.getAsJsonObject().getAsJsonArray("vector");
        return null;
    }

    /** {valores fixos, formulas (ou null)}; um numero so vale para os tres eixos (escala uniforme). */
    private static Object[] vector(JsonArray a) {
        if (a == null || a.size() == 0) return null;
        float[] v = new float[3];
        Molang.Expr[] x = new Molang.Expr[3];
        boolean any = false;
        for (int j = 0; j < 3; j++) {
            JsonElement e = a.get(Math.min(j, a.size() - 1));
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
                v[j] = e.getAsFloat();
                continue;
            }
            String s = e.getAsString();
            Molang.Expr ex = Molang.parse(s);
            if (ex != null) {
                v[j] = (float) ex.eval(0);
                x[j] = ex;
                any = true;
            } else v[j] = fixed(s);
        }
        return new Object[]{v, any ? x : null};
    }

    /** Parte fixa de uma formula que nao deu para ler. */
    private static float fixed(String s) {
        s = s.trim();
        int i = 0;
        if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
        while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
        try {
            return i == 0 ? 0f : Float.parseFloat(s.substring(0, i));
        } catch (NumberFormatException ex) {
            return 0f;
        }
    }
}
