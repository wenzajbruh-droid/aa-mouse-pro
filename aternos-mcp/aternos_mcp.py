"""Server MCP sederhana untuk mengontrol server Aternos.

Belum diuji langsung. Memakai library tidak resmi python-aternos.
Jalankan: python aternos_mcp.py
"""
import os

from mcp.server.fastmcp import FastMCP
from python_aternos import Client

USER = os.environ["ATERNOS_USER"]
PASSWORD = os.environ["ATERNOS_PASS"]
# Jadikan path rahasia agar URL tidak mudah ditebak orang lain
SECRET_PATH = "/" + os.environ.get("MCP_SECRET", "ganti-dengan-kode-acak")

mcp = FastMCP(
    "aternos",
    host="0.0.0.0",
    port=int(os.environ.get("PORT", "8000")),
    streamable_http_path=SECRET_PATH,
)

_client = None


def get_server():
    """Login sekali, lalu ambil server pertama di akun."""
    global _client
    if _client is None:
        _client = Client.from_credentials(USER, PASSWORD)
    servers = _client.list_servers()
    if not servers:
        raise RuntimeError("Tidak ada server di akun Aternos ini.")
    return servers[0]


@mcp.tool()
def server_status() -> str:
    """Cek status server Aternos (online/offline/loading) dan jumlah pemain."""
    s = get_server()
    s.fetch()
    return f"Status: {s.status}, pemain: {s.players_count}/{s.slots}, alamat: {s.address}"


@mcp.tool()
def start_server() -> str:
    """Nyalakan server Aternos."""
    s = get_server()
    s.start()
    return "Perintah start dikirim. Cek status beberapa menit lagi."


@mcp.tool()
def stop_server() -> str:
    """Matikan server Aternos."""
    s = get_server()
    s.stop()
    return "Perintah stop dikirim."


if __name__ == "__main__":
    mcp.run(transport="streamable-http")
