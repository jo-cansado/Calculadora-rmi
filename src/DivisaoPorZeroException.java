public class DivisaoPorZeroException extends OperacaoInvalidaException {

    private static final long serialVersionUID = 1L;

    public DivisaoPorZeroException() {
        super("divisão por zero");
    }
}
