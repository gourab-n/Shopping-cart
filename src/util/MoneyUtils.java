package util;

import java.math.BigInteger;

public final class MoneyUtils {
    private MoneyUtils() {}

    /** Convert rupees (e.g. 19.99) to paise (1999). */
    public static BigInteger rupeesToPaise(double amount) {
        return BigInteger.valueOf(Math.round(amount * 100));
    }

    public static BigInteger percentOf(BigInteger amount, int percent) {
        return amount.multiply(BigInteger.valueOf(percent)).divide(BigInteger.valueOf(100));
    }

    public static BigInteger subtract(BigInteger a, BigInteger b) {
        BigInteger result = a.subtract(b);
        return result.signum() < 0 ? BigInteger.ZERO : result;
    }

    /** Format paise for display (e.g. 1999 → "Rs. 19.99"). Uses ASCII "Rs." so Windows consoles print correctly. */
    public static String format(BigInteger paise) {
        long value = paise.longValue();
        return String.format("Rs. %d.%02d", value / 100, Math.abs(value % 100));
    }
}
