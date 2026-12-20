import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.RMISocketFactory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mantém as conexões do cliente com vários processos servidores ao mesmo
 * tempo. Usado tanto pelo cliente de terminal quanto pelo cliente gráfico.
 */
public class GerenciadorConexoes {

    /** Tempo máximo para abrir a conexão TCP com um servidor. */
    public static final int TIMEOUT_CONEXAO_MS = 5000;
    /** Tempo máximo esperando a resposta de uma chamada remota. */
    public static final int TIMEOUT_RESPOSTA_MS = 15000;

    private final Map<String, Conexao> conexoes = new LinkedHashMap<>();

    /**
     * Sem estes limites, tentar conectar a um IP inexistente deixa o processo
     * travado por minutos. Deve ser chamado no início do main, antes de
     * qualquer uso do RMI (clientes e servidor).
     */
    public static void configurarTimeouts() {
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", String.valueOf(TIMEOUT_RESPOSTA_MS));
        try {
            RMISocketFactory.setSocketFactory(new RMISocketFactory() {
                @Override
                public Socket createSocket(String host, int port) throws IOException {
                    Socket socket = new Socket();
                    socket.connect(new InetSocketAddress(host, port), TIMEOUT_CONEXAO_MS);
                    return socket;
                }

                @Override
                public ServerSocket createServerSocket(int port) throws IOException {
                    return new ServerSocket(port);
                }
            });
        } catch (IOException e) {
            // já configurado
        }
    }

    /** Nomes publicados no RMI Registry de ip:porta. */
    public static String[] listarRegistry(String ip, int porta) throws RemoteException {
        return LocateRegistry.getRegistry(ip, porta).list();
    }

    /**
     * Localiza o servidor no registry (lookup), confirma que ele responde e
     * guarda a conexão. Conectar de novo ao mesmo servidor substitui a antiga.
     */
    public Conexao conectar(String ip, int porta, String nome) throws RemoteException, NotBoundException {
        Registry registry = LocateRegistry.getRegistry(ip, porta);
        Object objeto = registry.lookup(nome);
        if (!(objeto instanceof Calculadora)) {
            throw new IllegalArgumentException("o objeto publicado como '" + nome + "' não é uma Calculadora");
        }
        Calculadora stub = (Calculadora) objeto;
        stub.getNomeRepositorio(); // primeira chamada remota: confirma que o servidor está vivo
        Conexao conexao = new Conexao(nome, ip, porta, stub);
        synchronized (this) {
            conexoes.put(conexao.getRotulo(), conexao);
        }
        return conexao;
    }

    public synchronized List<Conexao> listar() {
        return new ArrayList<>(conexoes.values());
    }

    public synchronized boolean remover(Conexao conexao) {
        return conexoes.remove(conexao.getRotulo()) != null;
    }

    public synchronized boolean estaVazio() {
        return conexoes.isEmpty();
    }

    /**
     * Encontra uma conexão pelo número na lista (1, 2, ...), pelo rótulo
     * completo (nome@ip:porta) ou só pelo nome, se ele for único.
     */
    public synchronized Conexao encontrar(String texto) {
        String t = texto.trim();
        List<Conexao> lista = listar();
        if (t.matches("\\d+")) {
            int indice = Integer.parseInt(t);
            if (indice >= 1 && indice <= lista.size()) {
                return lista.get(indice - 1);
            }
        }
        if (conexoes.containsKey(t)) {
            return conexoes.get(t);
        }
        Conexao achada = null;
        for (Conexao c : lista) {
            if (c.getNome().equalsIgnoreCase(t)) {
                if (achada != null) {
                    throw new IllegalArgumentException("há mais de um servidor chamado '" + t
                            + "'; use nome@ip:porta ou o número da lista");
                }
                achada = c;
            }
        }
        if (achada == null) {
            throw new IllegalArgumentException("não há conexão com o servidor '" + t + "'");
        }
        return achada;
    }
}
