#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

echo "=== ASTRA MOBILE • Preparação Termux ==="
pkg update -y
pkg upgrade -y
pkg install -y git gh nano openssh curl unzip

echo
echo "Ferramentas instaladas."
echo "Agora autentique no GitHub com:"
echo "  gh auth login"
echo
echo "Escolha GitHub.com, HTTPS e autenticação pelo navegador."
echo "Depois entre na pasta AstraMobile e execute:"
echo "  bash scripts/publicar.sh SEU_USUARIO/SEU_REPOSITORIO"
