#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

REPO="${1:-}"
if [[ -z "$REPO" || "$REPO" != */* ]]; then
  echo "Uso: bash scripts/publicar.sh USUARIO/REPOSITORIO"
  exit 1
fi

if ! command -v git >/dev/null || ! command -v gh >/dev/null; then
  echo "Instale as ferramentas primeiro: bash scripts/preparar-termux.sh"
  exit 1
fi
if ! gh auth status >/dev/null 2>&1; then
  echo "Autentique primeiro com: gh auth login"
  exit 1
fi

if [[ ! -d .git ]]; then
  git init -b main
fi
git add .
if ! git diff --cached --quiet; then
  git commit -m "Astra Mobile: atualizar projeto"
fi

if ! git remote get-url origin >/dev/null 2>&1; then
  git remote add origin "https://github.com/${REPO}.git"
fi

git branch -M main
git push -u origin main

echo
echo "Código enviado. O push para main inicia automaticamente a compilação no GitHub Actions."
echo "Para acompanhar:"
echo "  gh run list --repo $REPO"
echo "  gh run watch --repo $REPO"
echo "Para baixar o APK quando terminar:"
echo "  gh run download --repo $REPO --name Astra-Mobile-1.4-debug"
