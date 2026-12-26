# Sincronização local do Clearly

`scripts/clearly_sync.py` sincroniza os dados do Clearly entre o Android
(depuração, via `adb` e `run-as com.clearly`) e uma cópia local no Linux. O
script usa apenas a biblioteca padrão do Python 3, não pareia dispositivos, não
instala nada e não registra conteúdo das tabelas.

## Uso

```sh
python3 scripts/clearly_sync.py --serial SEU_SERIAL --once
```

Sem `--once`, o script executa uma rodada a cada 30 segundos. Falhas de conexão
ou de comando `adb` são registradas e a próxima tentativa ocorre após o
intervalo. Conflitos e bancos inválidos param a execução sem sobrescrever dados.
Use `--interval N` para alterar o intervalo em segundos.

`--serial` é obrigatório e aceita apenas letras e números (serial de hardware).

## Descoberta do dispositivo

1. O script consulta `adb devices -l`.
2. Prefere o dispositivo USB cujo nome é exatamente o serial informado.
3. Se não houver USB, procura um serviço mDNS já pareado no formato
   `adb-SERIAL-..._adb-tls-connect._tcp`.
4. Confere `getprop ro.serialno` no destino antes de qualquer acesso ao banco.

Nenhum comando de pareamento é executado.

## Arquivos locais

- Banco local: `~/.local/share/clearly/SERIAL/clearly.db`
- Baseline do dispositivo: `~/.local/share/clearly/SERIAL/baseline.json`
- Lock de instância: `~/.local/share/clearly/SERIAL/sync.lock`
- Backups anteriores: `~/.local/share/clearly/SERIAL/backups/`
- Cache temporário: `~/.local/share/clearly/SERIAL/cache/`

Diretórios são criados com permissão `0700`; banco, baseline, backups e
temporários usam `0600`. O lock impede duas sincronizações simultâneas para o
mesmo serial.

## Leitura do Android

O snapshot é criado no cache privado do app com
`run-as com.clearly sqlite3 -readonly databases/clearly.db ".backup cache/..."`
e lido com `adb exec-out run-as com.clearly cat` para um arquivo temporário
local único. O snapshot remoto e seus sidecars (`-wal`, `-shm` e `-journal`)
são removidos do Android em `finally`; o temporário local e seus sidecars são
removidos em `finally` em todos os caminhos, sem tocar nos sidecars do banco
vivo. Todas as chamadas `adb` possuem tempo limite e verificam código de
retorno e mensagens de erro.

## Validação e hash lógico

Antes de usar qualquer banco, o script abre uma transação de leitura (`BEGIN`)
para que validação, hash e contagem enxerguem um estado consistente, mesmo com
escritores concorrentes, e confere:

- `PRAGMA quick_check` igual a `ok`;
- `PRAGMA user_version` igual a 3, 4, 5 ou 6;
- `room_master_table` com o `identityHash` do schema Room correspondente ao app
  (versão 3, 4, 5 ou 6);
- colunas de `loans`, `cards`, `recurring`, `payments` e `setup` conforme
  `app/schemas/com.clearly.data.ClearlyDatabase/3.json`, `4.json`, `5.json` ou
  `6.json`.

A versão 4 acrescenta apenas a coluna anulável `loans.totalInstallments`;
empréstimos antigos permanecem válidos com `NULL` e mantêm o comportamento
legado. A versão 5 acrescenta a coluna anulável `bank` ao final de `loans` e
`cards`; registros antigos permanecem válidos sem banco. A versão 6 acrescenta
as colunas anuláveis `cards.closingDay` (INTEGER) e `cards.invoices` (TEXT);
cartões antigos permanecem válidos com `NULL`. Bancos v3, v4 e v5 continuam
aceitos.

Hashes e baselines oficiais v3, v4 e v5 são preservados no upgrade: um banco v6
sem `closingDay` nem `invoices` preenchidos em `cards` projeta para v5 antes da
regra de bancos; um banco v5 sem nenhum `bank` preenchido em `loans` ou `cards`
projeta para v4; se também não houver `totalInstallments` preenchido, projeta
para v3. Quando qualquer `bank` estiver preenchido em `loans` ou `cards`, o hash
v5 completo é usado, incluindo `bank`. Quando houver `closingDay` ou `invoices`
preenchido em `cards`, o hash v6 completo é usado. Um baseline v3, v4 ou v5 é
aceito após o upgrade e passa a ser gravado como v6.

O hash lógico é calculado com SHA-256 sobre as linhas ordenadas dessas cinco
tabelas, incluindo os nomes das tabelas, colunas e valores com distinção de tipo
e de `NULL`. O baseline guarda um hash para o Android e outro para o Linux,
separadamente por serial, e é gravado de forma atômica.

A condição de banco vazio ignora `setup`, que não é dado financeiro: só contam
registros em `loans`, `cards`, `recurring` e `payments`.

## Decisões da sincronização

- **Linux ausente:** importa o snapshot Android validado, de forma atômica, e
  grava o baseline. É o único caso de importação inicial.
- **Hashes iguais:** apenas confirma o baseline; se ele já estiver correto para
  os dois hashes, não é regravado a cada ciclo.
- **Bancos diferentes sem baseline:** para e avisa, sem sobrescrever.
- **Somente o Android mudou:** cria um backup do banco local atual e aplica o
  snapshot Android em uma transação `BEGIN IMMEDIATE`, revalidando o hash local
  antes de alterar as cinco tabelas de dados e o resultado antes do `COMMIT`.
  Em erro, a transação é desfeita. Se a conferência posterior ao commit indicar
  divergência (por exemplo, edição concorrente), a sincronização para sem
  restaurar o backup, para não sobrescrever essas edições, e o baseline não
  avança. Alterações em `cards.closingDay` e `cards.invoices` são sincronizadas
  como qualquer outro dado financeiro.
- **Somente o Linux mudou:** aguarda o processo `com.clearly` fechar (`pidof`),
  salva o snapshot Android anterior em `backups/`, gera um snapshot SQLite
  consistente do banco local e o envia para o cache privado do app. A aplicação
  no Android usa `sqlite3 -bail` e um SQL fixo que:
  1. anexa o snapshot anterior e o novo;
  2. abre `BEGIN IMMEDIATE`;
  3. compara o banco ativo com o snapshot anterior em todas as tabelas e nos
     dois sentidos (`EXCEPT`), abortando em qualquer divergência;
  4. apaga e insere somente os dados das cinco tabelas, sem copiar arquivo
     sobre o banco ativo;
  5. confirma a transação.

  Depois da aplicação, o script faz um novo snapshot, valida e compara o hash
  com o banco local. Só então o baseline é avançado.
- **Ambos mudaram:** para e avisa, sem sobrescrever.
- **Versões diferentes entre Android e Linux:** para sem gravar no banco nem no
  baseline e orienta abrir ambos os apps atualizados. O script não migra
  automaticamente o banco local.
- **Banco vazio sobre banco populado:** em qualquer direção, a propagação é
  recusada quando o snapshot de origem não tem registros nas tabelas
  financeiras (ignorando `setup`) e o destino possui dados.

## Testes

Os testes usam bancos SQLite temporários e um dispositivo falso; não executam
`adb` nem acessam dados reais.

```sh
python3 -B -m unittest scripts.test_clearly_sync -v
```

Cobrem descoberta USB/mDNS e conferência de serial, validação de schema e
`quick_check`, hash lógico, ida e volta, conflitos, recusa de banco vazio,
rollback, concorrência de transação e lock de instância, além de limpeza de
temporários e sidecars WAL, `setup` ignorado no vazio, visão consistente na
inspeção, edição concorrente pós-commit sem restauração, baseline já correto
sem regravação, sincronização de `totalInstallments`, `bank`, `closingDay` e
`invoices` nas duas direções, transições v3/v4/v5/v6 com baselines oficiais
anteriores, projeção v6 sem dados de cartão para v5 antes da regra de bancos,
mudança de faturas, divergência de versões sem gravação, e cobertura sem banco
real.
