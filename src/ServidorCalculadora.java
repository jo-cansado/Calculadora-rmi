import java.net.InetAddress;
import java.net.NetworkInterface;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;
import java.rmi.server.UnicastRemoteObject;
import java.util.EnumSet;
import java.util.Set;

/**
 * Processo servidor: publica um repositório de métodos no RMI Registry.
 *
 * Uso: java ServidorCalculadora <nome> <ip> <porta> [métodos]
 *
 *   nome     nome do repositório, usado pelo cliente no lookup
 *   ip       endereço desta máquina que os clientes vão usar para chegar aqui
 *   porta    porta do RMI Registry (e também do objeto remoto)
 *   métodos  opcional: quais métodos este repositório oferece, por código,
 *            nome ou faixa. Ex.: "1-4", "5,6,8,11", "todos" (padrão)
 *
 * Vários servidores podem rodar ao mesmo tempo, cada um com seu nome, porta
 * e conjunto de métodos.
 */
public class ServidorCalculadora {

    // Referências estáticas: impedem que o objeto remoto seja coletado pelo GC.
    private static CalculadoraImpl implementacao;
    private static Registry registryProprio;

    public static void main(String[] args) {
        if (args.length < 3 || args.length > 4) {
            uso();
            System.exit(1);
        }

        String nome = args[0];
        String ip = args[1];
        int porta;
        Set<Operacao> metodos;
        try {
            porta = lerPorta(args[2]);
            metodos = args.length == 4 ? lerMetodos(args[3]) : EnumSet.allOf(Operacao.class);
        } catch (IllegalArgumentException e) {
            System.err.println("Erro: " + e.getMessage());
            uso();
            System.exit(1);
            return;
        }

        avisarSeIpNaoForLocal(ip);

        // Endereço que vai dentro do stub entregue aos clientes. Sem isso o
        // Java pode anunciar 127.0.1.1 ou um IPv6 de enlace local, e clientes
        // em outras máquinas não conseguem conectar.
        System.setProperty("java.rmi.server.hostname", ip);
        GerenciadorConexoes.configurarTimeouts();

        try {
            Registry registry;
            boolean proprio;
            try {
                registry = LocateRegistry.createRegistry(porta);
                registryProprio = registry;
                proprio = true;
            } catch (ExportException e) {
                // Porta ocupada: assume que é um registry de outro servidor
                // nesta mesma máquina e publica o nome nele.
                registry = LocateRegistry.getRegistry("127.0.0.1", porta);
                proprio = false;
            }

            verificarNomeLivre(registry, nome);

            implementacao = new CalculadoraImpl(nome, metodos);
            // No registry próprio, o objeto usa a mesma porta: um único
            // ponto de entrada (útil para firewall). Num registry de outro
            // processo, a porta já está em uso e o objeto recebe uma livre.
            Calculadora stub = (Calculadora) UnicastRemoteObject.exportObject(implementacao, proprio ? porta : 0);
            registry.rebind(nome, stub);

            final Registry registryUsado = registry;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> encerrar(registryUsado, nome)));

            imprimirResumo(nome, ip, porta, proprio, metodos);
        } catch (IllegalStateException e) {
            System.err.println("Erro: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Ocorreu um erro no servidor: " + e);
            System.exit(1);
        }
    }

    private static void uso() {
        System.err.println("Uso: java ServidorCalculadora <nome> <ip> <porta> [métodos]");
        System.err.println("  Ex.: java ServidorCalculadora Basica 192.168.0.10 1099 1-4");
        System.err.println("       java ServidorCalculadora Cientifica 192.168.0.10 1100 5-12");
        System.err.println("  métodos: códigos, nomes ou faixas separados por vírgula; padrão: todos");
        for (Operacao op : Operacao.values()) {
            System.err.println("    " + op.descricao());
        }
    }

    private static int lerPorta(String texto) {
        try {
            int porta = Integer.parseInt(texto.trim());
            if (porta < 1 || porta > 65535) {
                throw new IllegalArgumentException("porta deve estar entre 1 e 65535");
            }
            return porta;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("porta inválida: " + texto);
        }
    }

    /** Lê listas como "1-4,9", "soma,divide" ou "todos". */
    static Set<Operacao> lerMetodos(String texto) {
        if (texto.trim().equalsIgnoreCase("todos")) {
            return EnumSet.allOf(Operacao.class);
        }
        Set<Operacao> resultado = EnumSet.noneOf(Operacao.class);
        for (String parte : texto.split(",")) {
            String p = parte.trim();
            if (p.isEmpty()) {
                continue;
            }
            if (p.matches("\\d+\\s*-\\s*\\d+")) {
                String[] limites = p.split("-");
                int de = Integer.parseInt(limites[0].trim());
                int ate = Integer.parseInt(limites[1].trim());
                for (int c = de; c <= ate; c++) {
                    resultado.add(exigirOperacao(String.valueOf(c)));
                }
            } else {
                resultado.add(exigirOperacao(p));
            }
        }
        if (resultado.isEmpty()) {
            throw new IllegalArgumentException("nenhum método informado");
        }
        return resultado;
    }

    private static Operacao exigirOperacao(String texto) {
        Operacao op = Operacao.porTexto(texto);
        if (op == null) {
            throw new IllegalArgumentException("método desconhecido: " + texto);
        }
        return op;
    }

    /** Evita derrubar sem querer outro servidor que já usa o mesmo nome. */
    private static void verificarNomeLivre(Registry registry, String nome) throws RemoteException {
        Calculadora existente;
        try {
            existente = (Calculadora) registry.lookup(nome);
        } catch (NotBoundException e) {
            return; // nome livre
        } catch (ClassCastException e) {
            throw new IllegalStateException("o nome '" + nome + "' já está em uso no registry por outro tipo de objeto");
        }
        try {
            existente.getNomeRepositorio();
        } catch (RemoteException e) {
            return; // registro antigo de um servidor que já caiu: será substituído
        }
        throw new IllegalStateException("já existe um servidor ativo com o nome '" + nome + "' nesta porta");
    }

    private static void avisarSeIpNaoForLocal(String ip) {
        try {
            InetAddress endereco = InetAddress.getByName(ip);
            if (!endereco.isLoopbackAddress() && !endereco.isAnyLocalAddress()
                    && NetworkInterface.getByInetAddress(endereco) == null) {
                System.err.println("Aviso: " + ip + " não parece ser um endereço desta máquina;"
                        + " os clientes podem não conseguir conectar.");
            }
        } catch (Exception e) {
            System.err.println("Aviso: não foi possível resolver o endereço " + ip + " (" + e.getMessage() + ")");
        }
    }

    private static void imprimirResumo(String nome, String ip, int porta, boolean proprio, Set<Operacao> metodos) {
        System.out.println("=== Servidor de Calculadora RMI ===");
        System.out.println("Repositório : " + nome);
        System.out.println("Endereço    : " + ip + ":" + porta
                + (proprio ? " (registry criado por este servidor)" : " (registry já existente nesta porta)"));
        System.out.println("Métodos (" + metodos.size() + "):");
        for (Operacao op : metodos) {
            System.out.println("   " + op.descricao());
        }
        System.out.println("No cliente : conectar " + ip + " " + porta + " " + nome);
        System.out.println("Servidor iniciado. Aguardando chamadas (Ctrl+C para encerrar)...");
    }

    private static void encerrar(Registry registry, String nome) {
        try {
            registry.unbind(nome);
        } catch (Exception ignorada) {
            // o registry pode já ter sido encerrado
        }
        try {
            UnicastRemoteObject.unexportObject(implementacao, true);
            if (registryProprio != null) {
                UnicastRemoteObject.unexportObject(registryProprio, true);
            }
        } catch (Exception ignorada) {
            // encerrando de qualquer forma
        }
        System.out.println("Servidor '" + nome + "' encerrado.");
    }
}
