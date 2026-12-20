/**
 * Erro de domínio lançado pelo servidor (parâmetro inválido, resultado
 * indefinido etc.). É uma exceção verificada: o RMI a serializa e o cliente
 * a recebe exatamente como foi lançada no servidor.
 */
public class OperacaoInvalidaException extends Exception {

    private static final long serialVersionUID = 1L;

    public OperacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
