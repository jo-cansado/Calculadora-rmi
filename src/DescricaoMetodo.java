import java.io.Serializable;

/**
 * Descrição de um método do repositório, enviada do servidor para o cliente
 * (código, nome, parâmetros e uma frase explicando o que faz).
 */
public class DescricaoMetodo implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int codigo;
    private final String nome;
    private final String descricao;
    private final String[] parametros;

    public DescricaoMetodo(int codigo, String nome, String descricao, String[] parametros) {
        this.codigo = codigo;
        this.nome = nome;
        this.descricao = descricao;
        this.parametros = parametros.clone();
    }

    public int getCodigo() {
        return codigo;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public String[] getParametros() {
        return parametros.clone();
    }

    /** Ex.: "potencia(base, expoente)". */
    public String getAssinatura() {
        return nome + "(" + String.join(", ", parametros) + ")";
    }

    @Override
    public String toString() {
        return String.format("[%2d] %-32s %s", codigo, getAssinatura(), descricao);
    }
}
