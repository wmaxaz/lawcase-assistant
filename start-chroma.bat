@echo off
title Chroma Vector Database

echo ========================================
echo   Starting Chroma Vector Database
echo ========================================
echo.

:: 检查 Python 是否安装
python --version >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Python not found! Please install Python first.
    pause
    exit /b 1
)

:: 检查 chromadb 是否安装
python -c "import chromadb" >nul 2>&1
if errorlevel 1 (
    echo [INFO] chromadb not found, installing...
    pip install chromadb
)

:: 启动 Chroma
echo [INFO] Starting Chroma server on http://localhost:8000
echo [INFO] Press Ctrl+C to stop
echo.

chroma run --host localhost --port 8000 --path %CD%\chroma_data

pause