# Calculadora distribuída com Java RMI

Projeto Final de Sistemas Distribuídos: evolução da "versão enxuta" da calculadora RMI
(mantida sem alterações em `../projeto_descricao/`).

Vários **processos servidores** rodam ao mesmo tempo, cada um com seu nome, IP, porta e
**repositório de métodos**. Os **clientes** (terminal ou interface gráfica Swing) se conectam
a um ou mais servidores, consultam os repositórios e executam os métodos remotamente.

## O que mudou em relação à versão enxuta

| Versão enxuta | Esta versão |
|---|---|
| Só `soma` era chamada remotamente; o resto era calculado no cliente | **16 métodos remotos**: 12 de cálculo + 4 de consulta ao repositório. O cliente não calcula nada |
| Servidor e cliente fixos em `localhost:1099` | Servidor recebe `<nome> <ip> <porta>`; cliente conecta a qualquer `ip porta nome` |
| Exigia `rmiregistry` iniciado à parte | O servidor cria o próprio registry (ou usa um já existente na mesma porta) |
| Nome fixo `"calculadora"`: um único servidor por registry | Cada servidor publica o próprio nome; vários podem compartilhar a mesma porta |
| Cliente fala com um servidor só | Cliente mantém várias conexões e alterna entre elas |
| Sem consulta ao repositório | `getNomeRepositorio`, `getQuantidadeMetodos`, `listarMetodos`, `buscarMetodo` |
| Divisão por zero tratada no cliente (e com bug) | Erros validados no servidor e devolvidos como exceções remotas |
| Menu numérico; entrada inválida derrubava o cliente | Prompt de comandos com tratamento de erros, e uma GUI Swing |

## Estrutura

```text
calculadora-rmi/
├── src/
│   ├── Calculadora.java            interface remota (16 métodos)
│   ├── CalculadoraImpl.java        objeto remoto: repositório de métodos do servidor
│   ├── ServidorCalculadora.java    processo servidor (nome, IP, porta, métodos)
│   ├── ClienteCalculadora.java     cliente de linha de comando
│   ├── ClienteGUI.java             cliente gráfico (Swing)
│   ├── DialogoConexao.java         janela "Conectar a um servidor" da GUI
│   ├── Estilo.java                 cores, fontes e componentes desenhados da GUI
│   ├── GerenciadorConexoes.java    conexões com vários servidores + timeouts
│   ├── Conexao.java                um servidor conectado (nome, ip, porta, stub)
│   ├── Invocador.java              mapeia cada operação para seu método remoto
│   ├── Operacao.java               catálogo das 12 operações (código, nome, parâmetros)
│   ├── DescricaoMetodo.java        descrição serializável de um método
│   ├── Numero.java / NumeroImpl.java   valor serializável trafegado nas chamadas
│   ├── Formatador.java             leitura/formatação de números
│   └── *Exception.java             OperacaoInvalida, DivisaoPorZero, MetodoIndisponivel
├── Docs/
│   ├── TESTES/
│   │   ├── windows/
│   │   ├── linux/
│   │   └── vm/
│   └── Calculadora_Distribuída_com_Java_RMI_Múltiplos_servidores_com_repositórios_de_métodos_remotos.pdf
├── compilar.sh / .bat
├── servidor.sh / .bat
├── cliente.sh / .bat
└── cliente-gui.sh / .bat
```

## Requisitos e compilação

JDK 11 ou mais recente (testado com OpenJDK 21).

```bash
./compilar.sh          # Linux/macOS
compilar.bat           # Windows
```

As classes vão para `bin/`.

## Servidor

```bash
./servidor.sh <nome> <ip> <porta> [métodos]
```

| Argumento | Significado |
|---|---|
| `nome` | Nome do repositório. É o nome publicado no registry e usado pelo cliente |
| `ip` | IP **desta máquina** na rede, pelo qual os clientes chegarão ao servidor |
| `porta` | Porta do RMI Registry (o objeto remoto usa a mesma porta quando o registry é próprio) |
| `métodos` | Opcional. Códigos, nomes ou faixas separados por vírgula: `1-4`, `5,6,8`, `soma,divide`. Padrão: `todos` |

Exemplos:

```bash
./servidor.sh Basica     192.168.0.10 1099 1-4
./servidor.sh Cientifica 192.168.0.10 1100 5-12
./servidor.sh Completo   192.168.0.11 1099
```

Comportamentos importantes:

- O IP informado é gravado em `java.rmi.server.hostname`. Sem isso o Java pode anunciar
  `127.0.1.1` ou um IPv6 de enlace local dentro do stub, e clientes de outras máquinas não
  conectam. Se o IP não pertencer à máquina, o servidor mostra um aviso.
- Se a porta já tiver um registry de outro servidor **na mesma máquina**, o novo servidor
  publica o nome dele nesse registry.
- Um segundo servidor com um nome que já está ativo é recusado. Se o dono do nome tiver
  caído, o registro antigo é substituído.
- Ctrl+C remove o nome do registry antes de encerrar.
- Cada chamada recebida aparece no console com horário, parâmetros, resultado e IP do cliente:

```text
[13:06:32] #8 potencia(2, 10) -> 1024  (cliente 192.168.0.20)
```

## Cliente de terminal

```bash
./cliente.sh [<ip> <porta> <nome>]...
```

Cada trinca opcional já conecta a um servidor ao iniciar.

| Comando | O que faz |
|---|---|
| `conectar <ip> <porta> <nome>` | Conecta a um processo servidor e o torna o atual |
| `registry <ip> <porta>` | Lista os nomes publicados num registry |
| `servidores` | Lista as conexões (`*` = atual) |
| `usar <servidor>` | Troca o servidor atual (pelo nome ou número da lista) |
| `desconectar [servidor]` | Remove uma conexão |
| `info` | Nome do repositório e número de métodos |
| `listar` | Lista os métodos do repositório |
| `buscar <código>` | Mostra um método e seus parâmetros |
| `exec <código\|nome> [valores]` | Executa um método remoto. Sem valores, pergunta cada parâmetro |
| `<nome do método> [valores]` | Atalho: `soma 2 3` é o mesmo que `exec 1 2 3` |
| `sair` | Encerra |

Acrescentar `@servidor` a `info`, `listar`, `buscar` ou `exec` usa outro servidor só naquele
comando, por exemplo `soma 2 3 @Basica`. Decimais podem ser escritos com ponto ou vírgula.

### Exemplo de sessão (saída real)

Servidores `Basica` (métodos 1–4) e `Extra` (9–12) compartilhando a porta 1099, e
`Cientifica` (todos) na porta 1100:

```text
$ ./cliente.sh 10.16.0.139 1099 Basica 10.16.0.139 1100 Cientifica
  Conectado a 'Basica' (4 métodos). Servidor atual: Basica@10.16.0.139:1099
  Conectado a 'Cientifica' (12 métodos). Servidor atual: Cientifica@10.16.0.139:1100
calc[Cientifica]> registry 10.16.0.139 1099
  Nomes publicados em 10.16.0.139:1099:
    - Extra
    - Basica
calc[Cientifica]> conectar 10.16.0.139 1099 Extra
  Conectado a 'Extra' (4 métodos). Servidor atual: Extra@10.16.0.139:1099
calc[Extra]> servidores
    1) Basica@10.16.0.139:1099
    2) Cientifica@10.16.0.139:1100
  * 3) Extra@10.16.0.139:1099
calc[Extra]> listar
  Métodos de 'Extra' (4):
    [ 9] porcentagem(valor, percentual)   Calcula percentual% de valor
    [10] aleatorio(min, max)              Inteiro aleatório entre min e max (inclusive)
    [11] logaritmo(x, base)               Logaritmo de x na base informada
    [12] valorAbsoluto(x)                 Valor absoluto (módulo) de x
calc[Extra]> porcentagem 200 15
  porcentagem(200, 15) = 30   [Extra@10.16.0.139:1099]
calc[Extra]> buscar 3
  Erro do servidor: o método de código 3 não está disponível no repositório 'Extra'
calc[Extra]> soma 0.1 0.2 @Basica
  soma(0.1, 0.2) = 0.3   [Basica@10.16.0.139:1099]
calc[Extra]> usar Cientifica
  Servidor atual: Cientifica@10.16.0.139:1100
calc[Cientifica]> buscar 5
  Código     : 5
  Método     : potencia(base, expoente)
  Descrição  : Eleva a base ao expoente
  Parâmetros : 2 (base, expoente)
  Para usar  : exec 5 <base> <expoente>
calc[Cientifica]> exec 5 2 10
  potencia(2, 10) = 1024   [Cientifica@10.16.0.139:1100]
calc[Cientifica]> divide
    a = 2,5
    b = 0.5
  divide(2.5, 0.5) = 5   [Cientifica@10.16.0.139:1100]
calc[Cientifica]> divide 7 0
  Erro do servidor: divisão por zero
calc[Cientifica]> fatorial 3.5
  Erro do servidor: fatorial exige um inteiro entre 0 e 170
calc[Cientifica]> potencia 10 400
  Erro do servidor: resultado grande demais para ser representado
```

Quando um servidor cai no meio da sessão, o cliente continua funcionando:

```text
calc[Cientifica]> fatorial 6
  Erro: não foi possível conectar (servidor fora do ar, IP/porta errados ou firewall)
calc[Cientifica]> conectar 10.16.0.139 1100 Cientifica
  Conectado a 'Cientifica' (12 métodos). Servidor atual: Cientifica@10.16.0.139:1100
calc[Cientifica]> fatorial 6
  fatorial(6) = 720   [Cientifica@10.16.0.139:1100]
```

Os comandos também podem vir de um arquivo (`./cliente.sh < roteiro.txt`). Nesse caso cada
comando é repetido na saída, o que facilita gerar sessões para o relatório.

## Cliente gráfico (Swing)

```bash
./cliente-gui.sh [<ip> <porta> <nome>]...
```

1. Clique em **Conectar servidor**. Na janela que abre, informe IP e porta do registry e
   clique em **Procurar**: os nomes publicados aparecem numa lista (os já conectados vêm
   marcados). Escolha um, ou digite o nome, e clique em **Conectar**.
2. Os servidores conectados aparecem à esquerda, com uma bolinha de status (verde: respondeu;
   vermelha: sem resposta). Ao selecionar um, a GUI consulta o nome do repositório, a
   quantidade de métodos e a lista de métodos.
3. Escolha um método na lista. O campo de busca filtra por nome ou descrição; digitar um
   código e teclar Enter chama `buscarMetodo(codigo)` no servidor.
4. Preencha os parâmetros e clique em **Executar em <servidor>** (ou tecle Enter). O
   resultado aparece em verde; erros do servidor (ex.: divisão por zero) em vermelho. Os
   últimos resultados ficam listados embaixo.
5. O log de chamadas remotas fica recolhido no rodapé (mostra só a última linha); clique nele
   para abrir o histórico completo.

As capturas de tela e os registros de execução estão organizados em `Docs/TESTES/`,
separados por ambiente:

- `windows/`: execução dos servidores e clientes no Windows.
- `linux/`: evidências dos testes realizados em Linux nativo.
- `vm/`: comunicação entre o cliente Linux Mint na máquina virtual e os servidores Windows.

## Métodos remotos

Consulta ao repositório:

| Método | Retorno |
|---|---|
| `getNomeRepositorio()` | nome do repositório |
| `getQuantidadeMetodos()` | quantidade de métodos de cálculo oferecidos |
| `listarMetodos()` | lista de `DescricaoMetodo` (código, assinatura, descrição) |
| `buscarMetodo(codigo)` | o método com esse código, ou `MetodoIndisponivelException` |

Cálculo:

| Código | Método | Erros tratados no servidor |
|---|---|---|
| 1 | `soma(a, b)` | |
| 2 | `subtrai(a, b)` | |
| 3 | `multiplica(a, b)` | |
| 4 | `divide(a, b)` | divisão por zero |
| 5 | `potencia(base, expoente)` | resultado indefinido ou grande demais |
| 6 | `raizQuadrada(x)` | x negativo |
| 7 | `resto(a, b)` | divisão por zero |
| 8 | `fatorial(n)` | n não inteiro, negativo ou > 170 |
| 9 | `porcentagem(valor, percentual)` | |
| 10 | `aleatorio(min, max)` | min > max |
| 11 | `logaritmo(x, base)` | x ≤ 0, base ≤ 0 ou base = 1 |
| 12 | `valorAbsoluto(x)` | |

Todos verificam se o método pertence ao repositório daquele servidor
(`MetodoIndisponivelException`) e recusam parâmetros nulos, infinitos ou NaN.

## Rodando em várias máquinas

1. Compile o projeto em todas as máquinas (ou copie a pasta `bin/`).
2. Descubra o IP de cada máquina servidora na rede (`hostname -I` no Linux, `ipconfig` no Windows).
3. Em cada máquina servidora: `./servidor.sh <nome> <IP-da-máquina> <porta>`.
4. Libere a porta no firewall da máquina servidora (por exemplo `sudo ufw allow 1099/tcp`).
   Use uma porta diferente por servidor, ou o servidor que criou o registry primeiro.
5. Em qualquer máquina: `./cliente.sh` ou `./cliente-gui.sh` e `conectar <IP> <porta> <nome>`.

As chamadas remotas rodam fora da thread da interface (`SwingWorker`), então a janela não
congela enquanto espera a rede. A interface é Swing puro, sem bibliotecas externas: os
botões, campos e cartões arredondados são desenhados em `Estilo.java`.

Se um IP estiver inacessível, o cliente desiste após 5 s em vez de travar. Uma chamada
sem resposta desiste após 15 s.


## Testes realizados

Os testes de ambiente documentados foram realizados em Windows e Linux Mint (máquina virtual),
utilizando OpenJDK 21.

### Windows

- Inicialização do servidor Básico na porta 1099.
- Inicialização do servidor Científico na porta 1100.
- Conexão dos clientes aos servidores.
- Registros e capturas de tela disponíveis em `Docs/TESTES/windows/`.

### Linux Mint (máquina virtual)

- Compilação do projeto utilizando `compilar.sh`.
- Conexão do cliente Linux ao servidor Básico executado no Windows.
- Conexão do cliente Linux ao servidor Científico executado no Windows.
- Teste de operações remotas, incluindo cálculo de fatorial.
- Comunicação entre sistemas operacionais diferentes.
- Evidências disponíveis em `Docs/TESTES/vm/`.

### Testes funcionais adicionais documentados anteriormente

- argumentos inválidos no servidor (porta, lista de métodos, IP que não é da máquina);
- dois servidores na mesma porta e um terceiro em outra porta;
- recusa de nome duplicado e substituição de registro de servidor que caiu;
- operações e seus casos de erro;
- 5 clientes simultâneos × 50 chamadas no mesmo servidor (250 resultados corretos);
- encerramento com Ctrl+C removendo o nome do registry compartilhado;
- servidor derrubado (`kill -9`) no meio da sessão, religado e reconectado pelo cliente;
- timeout de 5 s ao conectar a um IP inalcançável;
- cliente gráfico conectado a dois servidores: busca por código, execução e erro vindo do servidor.

### Testes realizados no Linux nativo

Os testes foram realizados no Linux nativo, utilizando o endereço IP `192.168.100.6`.

- Compilação do projeto com `./compilar.sh`.
- Inicialização do servidor Básico na porta `1099`, disponibilizando os métodos 1 a 4.
- Inicialização do servidor Científico na porta `1100`, disponibilizando os métodos 5 a 12.
- Inicialização do cliente gráfico Swing por meio de `./cliente-gui.sh`.
- Conexão do cliente gráfico com os dois servidores locais.
- Execução de operações de soma no servidor Básico e fatorial no servidor Científico, com resultados corretos.

As capturas de tela e os registros dos servidores estão disponíveis em `Docs/TESTES/linux/`.

No terminal do Windows, se os acentos aparecerem incorretamente, execute `chcp 65001` antes
de iniciar a aplicação.
