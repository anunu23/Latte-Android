#!/data/data/com.termux/files/usr/bin/bash
# Script tự động khởi tạo Git & đẩy dự án Latte lên GitHub từ Termux

set -e

echo "=================================================="
echo "  🚀 Latte Android - Termux GitHub Pusher"
echo "=================================================="

if ! command -v git &> /dev/null; then
    echo "📦 Đang cài đặt git trên Termux..."
    pkg update -y && pkg install -y git
fi

read -p "👤 Nhập tên Git của bạn (VD: Minh Nguyen): " GIT_NAME
read -p "📧 Nhập email GitHub/Gmail của bạn: " GIT_EMAIL
read -p "🔗 Nhập URL GitHub Repo trống (VD: https://github.com/username/Latte.git): " REPO_URL

if [ -z "$REPO_URL" ]; then
    echo "❌ Bạn chưa nhập URL GitHub Repository!"
    exit 1
fi

git config user.name "${GIT_NAME:-Latte Developer}"
git config user.email "${GIT_EMAIL:-dev@gmail.com}"

if [ ! -d ".git" ]; then
    git init
fi

git branch -M main
git add .
git commit -m "feat: initial Latte native Android app (Feed, Synced YT Music Chat & 2-col Connect)" || true

if git remote | grep -q "^origin$"; then
    git remote set-url origin "$REPO_URL"
else
    git remote add origin "$REPO_URL"
fi

echo "🔑 Lưu ý: Khi GitHub hỏi Password, hãy dán Personal Access Token (PAT) của bạn."
git push -u origin main

echo "✅ Đẩy code thành công! Vào tab 'Actions' trên GitHub Repo để tải file APK tự động build."
