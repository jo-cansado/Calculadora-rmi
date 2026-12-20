/**
 * Valor numérico trafegado entre cliente e servidor.
 * Por ser Serializable, é empacotado (marshalling) pelo RMI a cada chamada.
 */
public interface Numero extends java.io.Serializable {
    double getValor();
}
