import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Conversões entre texto e número usadas pelos dois clientes e pelo servidor. */
public final class Formatador {

    private Formatador() {
    }

    /** Mostra 5.0 como "5" e 0.1 + 0.2 como "0.3" (até 10 casas decimais). */
    public static String formatar(double valor) {
        if (Double.isNaN(valor) || Double.isInfinite(valor)) {
            return Double.toString(valor);
        }
        if (valor == Math.rint(valor) && Math.abs(valor) < 1e15) {
            return Long.toString((long) valor);
        }
        if (Math.abs(valor) >= 1e15 || Math.abs(valor) < 1e-6) {
            return new DecimalFormat("0.##########E0", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(valor);
        }
        return new BigDecimal(valor).setScale(10, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    /** Lê um número aceitando vírgula ou ponto como separador decimal. */
    public static double ler(String texto) {
        String t = texto.trim().replace(',', '.');
        double valor;
        try {
            valor = Double.parseDouble(t);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + texto.trim() + "' não é um número válido");
        }
        if (Double.isNaN(valor) || Double.isInfinite(valor)) {
            throw new IllegalArgumentException("'" + texto.trim() + "' não é um número finito");
        }
        return valor;
    }
}
