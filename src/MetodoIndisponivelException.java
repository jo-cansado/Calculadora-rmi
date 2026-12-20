/**
 * Lançada quando o cliente pede um método que não existe ou que não faz parte
 * do repositório deste processo servidor.
 */
public class MetodoIndisponivelException extends OperacaoInvalidaException {

    private static final long serialVersionUID = 1L;

    public MetodoIndisponivelException(String metodo, String repositorio) {
        super("o método " + metodo + " não está disponível no repositório '" + repositorio + "'");
    }
}
