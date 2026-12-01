# Datasets Sintéticos

Esta pasta contém os scripts de geração e os dois datasets em CSV usados nos testes de escalabilidade (Naive Bayes e Regressão Logística).

## Estrutura dos arquivos

Os dois arquivos seguem o mesmo schema (`f1,f2,f3,f4,label`), com 150.000 amostras, 4 features contínuas e `label` binária (`0` ou `1`).

| Arquivo | Script | Distribuição | Parâmetros por classe |
| :--- | :--- | :--- | :--- |
| `dataset_normal.csv` | `gerar_dataset_normal.py` | Normal (Gaussiana) | `label = 0`: média `-1.5`, desvio padrão `1.2`; `label = 1`: média `1.5`, desvio padrão `1.2` |
| `dataset_exponencial.csv` | `gerar_dataset_exponencial.py` | Exponencial | `label = 0`: `lambda = 1.5` (média ~`0.67`); `label = 1`: `lambda = 0.4` (média `2.50`) |

## Diferença entre as distribuições

Embora os dois arquivos tenham o mesmo schema, as features seguem comportamentos estatísticos distintos:

- `dataset_normal.csv` (Normal): os valores são simétricos em torno da média de cada classe (`-1.5` e `+1.5`), assumem números negativos e positivos e têm a mesma variância (`1.44`) nas duas classes. Como os dados seguem exatamente uma curva Gaussiana, a premissa do Naive Bayes Gaussiano é atendida.
- `dataset_exponencial.csv` (Exponencial): os valores são estritamente positivos e assimétricos à direita (concentrados próximos de zero, com cauda longa). Além disso, na Exponencial a variância depende da taxa (`1 / lambda^2`), resultando em dispersões diferentes entre as classes (`~0.44` na classe `0` contra `6.25` na classe `1`) e quebrando a suposição de normalidade do Naive Bayes Gaussiano.

## Processo de geração

A cada linha gerada, a `label` é sorteada de forma uniforme entre `0` e `1` com `seed = 42`. Em seguida, os valores de `f1` a `f4` são amostrados de forma independente de acordo com a distribuição correspondente à classe sorteada.

Como as classes são intercaladas aleatoriamente ao longo do arquivo, qualquer prefixo usado nos testes incrementais (por exemplo, `10k`, `30k`, `50k` até `150k` linhas) mantém proporção próxima de 50% para cada classe, permitindo também aplicar um train/test split direto sobre a fatia selecionada.

## Como gerar novamente

```bash
python Dados/gerar_dataset_normal.py
python Dados/gerar_dataset_exponencial.py
```

Parâmetros opcionais aceitos pelos dois scripts: `--n` (quantidade de linhas, padrão `150000`), `--features` (quantidade de atributos, padrão `4`), `--seed` (padrão `42`) e `--out` (caminho de saída).
