package com.dmzkicontrol.client.body;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Formulas Molang dos arquivos de animacao do DMZ ("42+math.sin(query.anim_time*600)*1.2"), calculadas no tempo do
 * clipe. So o que aparece nas animacoes de corpo: numeros, + - * /, parenteses, comparacao, ternario,
 * query.anim_time e as funcoes math.* (seno e cosseno em graus, como no Bedrock). Variavel desconhecida vale 0.
 */
final class Molang {
    interface Expr {
        double eval(double t);
    }

    private final String s;
    private int i;

    private Molang(String s) {
        this.s = s.toLowerCase(Locale.ROOT).replace(" ", "");
    }

    /** Formula pronta, ou null se nao der para ler (quem chama fica com a parte fixa). */
    static Expr parse(String src) {
        try {
            Molang m = new Molang(src);
            Expr e = m.ternary();
            if (m.i != m.s.length()) return null;
            return e;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private Expr ternary() {
        Expr c = compare();
        if (eat('?')) {
            Expr a = ternary();
            if (!eat(':')) throw new IllegalStateException();
            Expr b = ternary();
            return t -> c.eval(t) != 0 ? a.eval(t) : b.eval(t);
        }
        return c;
    }

    private Expr compare() {
        Expr a = sum();
        for (String op : new String[]{"<=", ">=", "==", "!=", "<", ">"}) {
            if (s.startsWith(op, i)) {
                i += op.length();
                Expr b = sum();
                return switch (op) {
                    case "<=" -> t -> a.eval(t) <= b.eval(t) ? 1 : 0;
                    case ">=" -> t -> a.eval(t) >= b.eval(t) ? 1 : 0;
                    case "==" -> t -> a.eval(t) == b.eval(t) ? 1 : 0;
                    case "!=" -> t -> a.eval(t) != b.eval(t) ? 1 : 0;
                    case "<" -> t -> a.eval(t) < b.eval(t) ? 1 : 0;
                    default -> t -> a.eval(t) > b.eval(t) ? 1 : 0;
                };
            }
        }
        return a;
    }

    private Expr sum() {
        Expr a = product();
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != '+' && c != '-') break;
            i++;
            Expr l = a, r = product();
            a = c == '+' ? t -> l.eval(t) + r.eval(t) : t -> l.eval(t) - r.eval(t);
        }
        return a;
    }

    private Expr product() {
        Expr a = unary();
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != '*' && c != '/') break;
            i++;
            Expr l = a, r = unary();
            a = c == '*' ? t -> l.eval(t) * r.eval(t) : t -> {
                double d = r.eval(t);
                return d == 0 ? 0 : l.eval(t) / d;
            };
        }
        return a;
    }

    private Expr unary() {
        if (eat('-')) {
            Expr e = unary();
            return t -> -e.eval(t);
        }
        if (eat('+')) return unary();
        if (eat('!')) {
            Expr e = unary();
            return t -> e.eval(t) == 0 ? 1 : 0;
        }
        return primary();
    }

    private Expr primary() {
        if (eat('(')) {
            Expr e = ternary();
            if (!eat(')')) throw new IllegalStateException();
            return e;
        }
        int st = i;
        char c = s.charAt(i);
        if (Character.isDigit(c) || c == '.') {
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            if (i < s.length() && s.charAt(i) == 'f') i++;
            double v = Double.parseDouble(s.substring(st, s.charAt(i - 1) == 'f' ? i - 1 : i));
            return t -> v;
        }
        while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) i++;
        String id = s.substring(st, i);
        if (id.isEmpty()) throw new IllegalStateException();
        if (eat('(')) {
            List<Expr> args = new ArrayList<>();
            if (!eat(')')) {
                do args.add(ternary()); while (eat(','));
                if (!eat(')')) throw new IllegalStateException();
            }
            return call(id, args);
        }
        return switch (id) {
            case "query.anim_time", "q.anim_time", "query.life_time", "q.life_time" -> t -> t;
            case "math.pi" -> t -> Math.PI;
            default -> t -> 0;
        };
    }

    private static Expr call(String f, List<Expr> a) {
        Expr x = a.isEmpty() ? t -> 0 : a.get(0);
        Expr y = a.size() > 1 ? a.get(1) : t -> 0;
        Expr z = a.size() > 2 ? a.get(2) : t -> 0;
        return switch (f) {
            case "math.sin" -> t -> Math.sin(Math.toRadians(x.eval(t)));
            case "math.cos" -> t -> Math.cos(Math.toRadians(x.eval(t)));
            case "math.abs" -> t -> Math.abs(x.eval(t));
            case "math.sqrt" -> t -> Math.sqrt(Math.max(0, x.eval(t)));
            case "math.floor" -> t -> Math.floor(x.eval(t));
            case "math.ceil" -> t -> Math.ceil(x.eval(t));
            case "math.round" -> t -> Math.round(x.eval(t));
            case "math.trunc" -> t -> (long) x.eval(t);
            case "math.pow" -> t -> Math.pow(x.eval(t), y.eval(t));
            case "math.min" -> t -> Math.min(x.eval(t), y.eval(t));
            case "math.max" -> t -> Math.max(x.eval(t), y.eval(t));
            case "math.mod" -> t -> {
                double d = y.eval(t);
                return d == 0 ? 0 : x.eval(t) % d;
            };
            case "math.clamp" -> t -> Math.max(y.eval(t), Math.min(z.eval(t), x.eval(t)));
            case "math.lerp" -> t -> x.eval(t) + (y.eval(t) - x.eval(t)) * z.eval(t);
            // aleatorio fica no meio: a pose e a mesma em todo cliente
            case "math.random", "math.random_integer" -> t -> (x.eval(t) + y.eval(t)) / 2;
            default -> t -> 0;
        };
    }

    private boolean eat(char c) {
        if (i < s.length() && s.charAt(i) == c) {
            i++;
            return true;
        }
        return false;
    }
}
