"""ml-worker: consome os pedidos de treinamento do RabbitMQ. Implementado no Pacote B (RF05/RNF02).

Ate o Pacote B entrar, este processo so fica de pe (para o docker compose subir sem erro).
"""

import time


def main() -> None:
    print("ml-worker: aguardando o Pacote B (treinamento assincrono).", flush=True)
    while True:
        time.sleep(60)


if __name__ == "__main__":
    main()
