/** Um processo servidor ao qual o cliente está conectado. */
public class Conexao {

    private final String nome;
    private final String ip;
    private final int porta;
    private final Calculadora stub;

    public Conexao(String nome, String ip, int porta, Calculadora stub) {
        this.nome = nome;
        this.ip = ip;
        this.porta = porta;
        this.stub = stub;
    }

    public String getNome() {
        return nome;
    }

    public String getIp() {
        return ip;
    }

    public int getPorta() {
        return porta;
    }

    /** Proxy local do objeto remoto: chamar um método nele é chamar o servidor. */
    public Calculadora getStub() {
        return stub;
    }

    public String getEndereco() {
        return ip + ":" + porta;
    }

    /** Ex.: "Basica@192.168.0.10:1099". */
    public String getRotulo() {
        return nome + "@" + getEndereco();
    }

    @Override
    public String toString() {
        return getRotulo();
    }
}
