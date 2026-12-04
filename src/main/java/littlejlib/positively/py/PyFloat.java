package littlejlib.positively.py;

import module java.base;

/** {@code repr(float)} as json.dumps writes it: shortest digits, exponent form when decpt <= -4 or > 16. */
public final class PyFloat {

    private PyFloat() { }

    public static String repr(double d) {
        if (Double.isNaN(d)) return "NaN";
        if (Double.isInfinite(d)) return d > 0 ? "Infinity" : "-Infinity";
        var sign = d < 0 || (d == 0 && 1 / d < 0) ? "-" : "";
        if (d == 0) return sign + "0.0";
        var bd = new BigDecimal(Double.toString(Math.abs(d))).stripTrailingZeros();
        var digits = bd.unscaledValue().toString();
        var decpt = digits.length() - bd.scale();
        return sign + format(digits, decpt);
    }

    static String format(String digits, int decpt) {
        var n = digits.length();
        if (decpt <= -4 || decpt > 16) {
            var exp = decpt - 1;
            var mant = n > 1 ? digits.charAt(0) + "." + digits.substring(1) : digits;
            return mant + "e" + (exp < 0 ? "-" : "+") + (Math.abs(exp) < 10 ? "0" : "") + Math.abs(exp);
        }
        if (decpt <= 0) return "0." + PyStr.rep('0', -decpt) + digits;
        if (decpt >= n) return digits + PyStr.rep('0', decpt - n) + ".0";
        return digits.substring(0, decpt) + "." + digits.substring(decpt);
    }
}
