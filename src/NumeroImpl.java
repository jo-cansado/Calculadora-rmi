public class NumeroImpl implements Numero {

    private static final long serialVersionUID = 1L;

    private final double num;

    public NumeroImpl(double val) {
        num = val;
    }

    @Override
    public double getValor() {
        return num;
    }

    @Override
    public String toString() {
        return Formatador.formatar(num);
    }
}
