"""Verifica os modos e captura o APK real em um emulador novo do Actions."""
from datetime import date, timedelta
from pathlib import Path
import json
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET


PACOTE = "br.julio.postits.teste"


def adb(*args, entrada=None):
    return subprocess.check_output(["adb", "-e", *args], input=entrada, timeout=60)


def abrir():
    adb("shell", "am", "start", "-W", "-n", PACOTE + "/br.julio.postits.MainActivity")


def localizar(texto):
    arvore = ET.Element("vazia")
    for _ in range(8):
        time.sleep(0.6)
        try:
            # O serviço de acessibilidade pode ainda estar aguardando a primeira janela.
            dump = adb("shell", "uiautomator", "dump", "/sdcard/tela.xml")
            if b"dumped" not in dump:
                continue
            arvore = ET.fromstring(adb("exec-out", "cat", "/sdcard/tela.xml"))
        except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired):
            continue
        for no in arvore.iter("node"):
            if no.get("resource-id") == "android:id/aerr_wait":
                x, y, x2, y2 = map(int, re.findall(r"\d+", no.get("bounds")))
                adb("shell", "input", "tap", str((x + x2) // 2), str((y + y2) // 2))
                break
            if texto in (no.get("text", "").splitlines() + [no.get("content-desc")]):
                return [int(n) for n in re.findall(r"\d+", no.get("bounds"))]
    raise RuntimeError(f"Não encontrei {texto}. Tela: {[n.get('text') for n in arvore.iter('node')]}")


def tocar(texto):
    x, y, x2, y2 = localizar(texto)
    adb("shell", "input", "tap", str((x + x2) // 2), str((y + y2) // 2))


def trocar(anterior, modo, esperado):
    """Escolhe um modo no seletor. O toque pode se perder enquanto o menu ainda abre: tenta de novo."""
    tocar(anterior)
    for tentativa in range(3):
        tocar(modo)
        try:
            return localizar(esperado)
        except RuntimeError:
            if tentativa == 2:
                raise


def capturar(nome, esperado):
    localizar(esperado)
    print("Conferido:", nome, flush=True)
    Path(f"previas/{nome}.png").write_bytes(adb("exec-out", "screencap", "-p"))


def exemplos():
    dados = [
        ("27.604/2025", "Contrato", "Protocolo", "Aguardando parecer", 42, "#ffe873"),
        ("12.345/2026", "Termo aditivo", "Jurídico", "Em análise", 18, "#a6d6ff"),
        ("3.210/2026", "Manutenção", "Ajustes", "Corrigir minuta", 3, "#ffa9c6"),
        ("5.102/2026", "Convênio", "Protocolo", "Revisão jurídica", 2, "#bdeb8f"),
        ("3.457/2026", "Contrato", "Análise", "Enviar minuta", 7, "#d3b8ff"),
        ("2.981/2026", "Ata de preços", "Assinatura", "Para assinatura", 5, "#ffc074"),
    ]
    notas = []
    for i, (numero, sub, etapa, tramite, dias, cor) in enumerate(dados):
        fluxo = ["Protocolo", "Análise", "Ajustes", "Assinatura", "Fim"]
        if etapa == "Jurídico":
            fluxo = ["Protocolo", "Jurídico", "Assinaturas", "Fim"]
        notas.append(dict(id=f"exemplo{i}", titulo=numero, subtitulo=sub, etapas=fluxo,
                          atual=etapa, tramite=tramite, cor=cor,
                          data=str(date.today() - timedelta(days=dias))))
    return json.dumps({"versao": 1, "postits": notas}).encode()


if __name__ == "__main__":
    assert os.environ.get("GITHUB_ACTIONS") == "true"
    adb("install", "Postits-teste.apk")  # Falha se já houver uma instalação.
    original = exemplos()
    adb("shell", f"run-as {PACOTE} sh -c 'mkdir -p files && cat >files/postits.json'",
        entrada=original)
    Path("previas").mkdir(exist_ok=True)
    abrir()
    time.sleep(5)
    capturar("lista", "27.604/2025")
    anterior = "Lista"
    for modo, nome, esperado in [
        ("Por etapa", "etapas", "Protocolo"),
        ("Mural", "mural", "Corrigir minuta"),
        ("Por tempo", "tempo", "42 dias"),
        ("Compacta", "compacta", "18 dias"),
        ("Painel", "painel", "Processos"),
    ]:
        trocar(anterior, modo, esperado)
        capturar(nome, esperado)
        anterior = modo
    tocar("Painel")
    tocar("Lista")
    tocar("Tema")
    tocar("Escuro")
    capturar("lista-escura", "27.604/2025")
    adb("shell", "am", "force-stop", PACOTE)
    abrir()
    localizar("Lista")
    tocar("27.604/2025")
    localizar("Salvar")
    assert adb("exec-out", "run-as", PACOTE, "cat", "files/postits.json") == original
