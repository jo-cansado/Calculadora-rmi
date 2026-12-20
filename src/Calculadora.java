import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Interface remota publicada por cada processo servidor.
 *
 * Tem 16 métodos remotos: 4 para consultar o repositório e 12 de cálculo.
 * Todo método de uma interface remota precisa declarar RemoteException.
 */
public interface Calculadora extends Remote {

    // ----- Consulta ao repositório -----

    /** Nome do repositório (o nome dado ao processo servidor). */
    String getNomeRepositorio() throws RemoteException;

    /** Quantos métodos de cálculo este repositório oferece. */
    int getQuantidadeMetodos() throws RemoteException;

    /** Lista os métodos de cálculo do repositório, em ordem de código. */
    List<DescricaoMetodo> listarMetodos() throws RemoteException;

    /** Busca um método pelo código; falha se ele não estiver no repositório. */
    DescricaoMetodo buscarMetodo(int codigo) throws RemoteException, MetodoIndisponivelException;

    // ----- Métodos de cálculo -----

    Numero soma(Numero a, Numero b) throws RemoteException, OperacaoInvalidaException;

    Numero subtrai(Numero a, Numero b) throws RemoteException, OperacaoInvalidaException;

    Numero multiplica(Numero a, Numero b) throws RemoteException, OperacaoInvalidaException;

    Numero divide(Numero a, Numero b) throws RemoteException, OperacaoInvalidaException;

    Numero potencia(Numero base, Numero expoente) throws RemoteException, OperacaoInvalidaException;

    Numero raizQuadrada(Numero x) throws RemoteException, OperacaoInvalidaException;

    Numero resto(Numero a, Numero b) throws RemoteException, OperacaoInvalidaException;

    Numero fatorial(Numero n) throws RemoteException, OperacaoInvalidaException;

    Numero porcentagem(Numero valor, Numero percentual) throws RemoteException, OperacaoInvalidaException;

    Numero aleatorio(Numero min, Numero max) throws RemoteException, OperacaoInvalidaException;

    Numero logaritmo(Numero x, Numero base) throws RemoteException, OperacaoInvalidaException;

    Numero valorAbsoluto(Numero x) throws RemoteException, OperacaoInvalidaException;
}
