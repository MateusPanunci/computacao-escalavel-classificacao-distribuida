#!/usr/bin/env bash
# Script auxiliar para rodar o sbt e registrar tanto erros de compilação
# quanto sucessos/falhas de execução em saida/historico_testes.txt (versionável no Git).

cd "$(dirname "$0")" || exit 1
mkdir -p saida

HISTORICO="saida/historico_testes.txt"
COMANDO="${*:-runMain TestePredict}"
DATA_HORA=$(date "+%Y-%m-%d %H:%M:%S")
TMP_OUT=$(mktemp)

echo "Executando: sbt \"$COMANDO\" ..."
sbt -no-colors "$COMANDO" 2>&1 | tee "$TMP_OUT"
STATUS=${PIPESTATUS[0]}

# Se houve falha na compilação ou no sbt antes mesmo do programa Scala gravar seu log:
if [ $STATUS -ne 0 ]; then
  {
    echo "============================================================"
    echo "Data/Hora : $DATA_HORA"
    echo "Comando   : sbt \"$COMANDO\""
    echo "Status    : FALHA (exit code $STATUS)"
    echo "------------------------------------------------------------"
    grep -E "^\[error\]|Exception|Error|at " "$TMP_OUT" || cat "$TMP_OUT"
    echo "============================================================"
    echo ""
  } >> "$HISTORICO"
  echo "-> Falha registrada em: naive-bayes/$HISTORICO"
else
  echo "-> Execução concluída com sucesso. Histórico em: naive-bayes/$HISTORICO"
fi

rm -f "$TMP_OUT"
exit $STATUS
