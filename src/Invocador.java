import java.net.SocketTimeoutException;
import java.rmi.ConnectException;
import java.rmi.ConnectIOException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.UnknownHostException;

/**
 * Chama no servidor o método remoto correspondente a cada operação.
 * Cada operação vira uma chamada RMI própria (calc.soma, calc.potencia...),
 * nada é calculado no cliente.
 */
public final class Invocador {

    private Invocador() {
    }

    public static Numero invocar(Calculadora calc, Operacao op, double[] v)
            throws RemoteException, OperacaoInvalidaException {
        if (v.length != op.getQuantidadeParametros()) {
            throw new IllegalArgumentException(op.descricao().getAssinatura() + " espera "
                    + op.getQuantidadeParametros() + " valor(es), mas recebeu " + v.length);
        }
        switch (op) {
            case SOMA:           return calc.soma(n(v[0]), n(v[1]));
            case SUBTRACAO:      return calc.subtrai(n(v[0]), n(v[1]));
            case MULTIPLICACAO:  return calc.multiplica(n(v[0]), n(v[1]));
            case DIVISAO:        return calc.divide(n(v[0]), n(v[1]));
            case POTENCIA:       return calc.potencia(n(v[0]), n(v[1]));
            case RAIZ_QUADRADA:  return calc.raizQuadrada(n(v[0]));
            case RESTO:          return calc.resto(n(v[0]), n(v[1]));
            case FATORIAL:       return calc.fatorial(n(v[0]));
            case PORCENTAGEM:    return calc.porcentagem(n(v[0]), n(v[1]));
            case ALEATORIO:      return calc.aleatorio(n(v[0]), n(v[1]));
            case LOGARITMO:      return calc.logaritmo(n(v[0]), n(v[1]));
            case VALOR_ABSOLUTO: return calc.valorAbsoluto(n(v[0]));
            default:
                throw new IllegalArgumentException("operação sem método remoto: " + op);
        }
    }

    private static Numero n(double valor) {
        return new NumeroImpl(valor);
    }

    /** Texto amigável para os erros que podem acontecer numa chamada remota. */
    public static String descreverErro(Throwable e) {
        if (e instanceof OperacaoInvalidaException) {
            return e.getMessage();
        }
        if (e instanceof NotBoundException) {
            return "o nome '" + e.getMessage() + "' não está publicado nesse registry";
        }
        if (e instanceof ConnectException || e instanceof ConnectIOException) {
            return "não foi possível conectar (servidor fora do ar, IP/porta errados ou firewall)";
        }
        if (e instanceof UnknownHostException) {
            return "endereço desconhecido: " + e.getMessage();
        }
        if (e instanceof RemoteException) {
            Throwable causa = e.getCause();
            if (causa instanceof SocketTimeoutException) {
                return "o servidor não respondeu a tempo";
            }
            return "falha de comunicação com o servidor: " + (causa != null ? causa : e.getMessage());
        }
        if (e instanceof IllegalArgumentException) {
            return e.getMessage();
        }
        return e.toString();
    }
}
