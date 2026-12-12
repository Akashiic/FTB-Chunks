# Auditoria de claims e automação no Forge 1.7.10

A revisão cobre o FTB Chunks, o FTB Teams e o FTB Library. O foco foi a autorização de ações, a sincronização das configurações, a persistência das equipes e o comportamento de máquinas em mundos diferentes.

## Configuração para o BuildCraft 7.1.27

1. No servidor, mantenha a regra global `fake_players.fake_players` em `CHECK` para respeitar as decisões de cada equipe.
2. Na equipe dona da claim, deixe a edição de blocos em **Aliados** e a opção de permitir todos os jogadores falsos desativada.
3. Em **Nomes/IDs de Jogadores Falsos Aliados**, adicione o UUID `77456a1f-b9f9-3f84-8863-ddef5b8e2209` como uma entrada. Também é possível usar `[BuildCraft]`. Preserve as outras entradas que deseja manter.
4. Para revogar essa autorização, remova a entrada. Confira se não existe outra permissão para o mesmo perfil.

**A permissão vale para máquinas de qualquer dono que usem o mesmo perfil.** O BuildCraft 7.1.27 cria um perfil compartilhado em [BuildCraftCore](https://github.com/BuildCraft/BuildCraft/blob/b84395c852c0aeb9aef29efec027dd65939e4595/common/buildcraft/BuildCraftCore.java#L273). A [Quarry usa esse perfil na quebra de blocos](https://github.com/BuildCraft/BuildCraft/blob/b84395c852c0aeb9aef29efec027dd65939e4595/common/buildcraft/core/lib/utils/BlockMiner.java#L95). O evento não identifica o proprietário da máquina. A opção por ID do proprietário só ajuda em mods que fornecem o UUID do jogador. A lista de aliados também se aplica às demais ações configuradas para Aliados.

## Correções

| Gravidade | Problema encontrado | Correção |
| --- | --- | --- |
| Crítica | Metadados de configuração enviados pelo cliente podiam tornar editáveis opções administrativas da equipe. | O servidor verifica o registro, tipo, visibilidade, permissão de edição e restrições do valor. |
| Alta | A instância reutilizada de FakePlayer podia apontar para outro mundo. | O mundo e as coordenadas do evento orientam a consulta de claims, blocos e regras de área livre. |
| Alta | Um jogador simulado podia herdar a dispensa administrativa de proteção por UUID. | A dispensa fica restrita a jogadores reais. Os modos globais e as permissões da equipe controlam as máquinas. |
| Alta | O cliente recebia propriedades privadas de outras equipes. Atualizações de claims privadas podiam revelar o dono a aliados. | As atualizações respeitam as regras de visibilidade da equipe e da claim. |
| Alta | Um balde cheio podia atingir o bloco vizinho sem verificar a claim de destino. | A verificação inclui a face de destino para recipientes cheios registrados no Forge. |
| Alta | Uma solicitação com equipe inválida podia afetar a equipe do solicitante. | O servidor rejeita a solicitação sem trocar a equipe selecionada. |
| Média | O Forge podia confundir subclasses de jogadores reais com máquinas. Havia tentativas de notificar jogadores sem conexão. | A identificação considera o FakePlayer do Forge e a conexão real. Máquinas ficam fora do fluxo de login, morte, chat e notificações. |
| Média | As permissões por ID podiam falhar em modo Privado e a lista podia ficar desatualizada. | A permissão por ID é independente da opção geral de aliados. A lista é consultada a cada decisão, aceita a forma curta BuildCraft para o perfil conhecido e pode ser esvaziada. |
| Média | Alterações pendentes podiam ser esquecidas após uma falha de gravação. | Equipes e claims mantêm a indicação de gravação pendente para o próximo salvamento. |
| Média | A transferência de chunks podia perder o carregamento quando a equipe estava online sem permissão de carga offline. | O cálculo considera os membros online, invalida os dados em cache e sincroniza a expiração. |
| Baixa | Avisos de território eram compartilhados pelos membros da equipe. Um registro inválido de acesso negado podia interromper a leitura do histórico. | Os avisos são individuais e consideram a dimensão. O histórico ignora entradas inválidas e limita gravações repetidas. |

## Verificação e limites

O teste de desenvolvimento em `ChunksClientHarness` cria um FakePlayer real pela fábrica do Forge no Nether e publica um evento de quebra contra uma claim do Overworld. Verifica recusa sem permissão, autorização por nome, recusa em Privado e os dois modos globais. O teste também verifica a renderização da claim no Nether. O código de teste fica fora do JAR de distribuição.

A validação usou o servidor integrado do Forge. Faltam a Quarry instalada, os plugins Bukkit e o proxy da instalação real. Uma máquina que muda o mundo sem emitir eventos compatíveis precisa de integração própria. O patch preserva as chaves das claims salvas. Se dois mundos do servidor tiverem a mesma chave lógica de dimensão, o isolamento dos arquivos do minimapa por UUID não separa essas claims. Antes de migrar dados antigos, confira as chaves e guarde uma cópia do mundo.

Para homologar, use uma cópia do servidor e teste uma Quarry do lado de fora de uma claim, com o alvo dentro. Verifique a recusa inicial, autorize o perfil e repita. Revogue a permissão e repita depois de reiniciar. Faça a mesma verificação em outro mundo nas mesmas coordenadas, incluindo a passagem pelo lobby.

## Comparação com o FTB Family oficial

- [FTB Chunks](https://github.com/FTBTeam/FTB-Chunks/tree/722cac88214e74cd1570fbb781765edca5f1e6ec) define as regras globais e os modos Público, Aliados e Privado. O port conserva esses modos. Há diferenças intencionais na precedência do bypass, na permissão de membro por UUID quando a opção geral de aliados está ativa e na leitura do mundo do evento. O reconhecimento da forma curta BuildCraft exige o perfil conhecido. O isolamento por UUID do Bukkit amplia a separação de mapas por servidor e dimensão.
- [FTB Teams](https://github.com/FTBTeam/FTB-Teams/tree/ae98de8cce0d1728f94982b82185169b3cbc697d) exige cargo de oficial ou superior para editar pelo painel. O port mantém essa exigência e acrescenta a validação das propriedades no servidor e a filtragem por destinatário.
- [FTB Library](https://github.com/FTBTeam/FTB-Library/tree/8f919622e47fecb240ef7bfd4ee24d71f18ec656) usa a classe do jogador para reconhecer subclasses no NeoForge. No Forge 1.7.10 o port reconhece o FakePlayer nativo e considera a conexão para distinguir jogadores reais em servidores híbridos.
