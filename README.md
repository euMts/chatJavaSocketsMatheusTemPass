# Chat Java com Sockets

Trabalho final de Programação Concorrente. Usei o Java 17 para desenvolver e testar o projeto.

## Como rodar

Na pasta do projeto, inicie o servidor. Ele usa a porta `50123`.

```sh
java -jar Servidor.jar
```

Abra outro terminal para cada cliente e informe o IP do servidor e seu apelido.

```sh
java -jar Cliente.jar 127.0.0.1 Matheus
java -jar Cliente.jar 127.0.0.1 Lucas
java -jar Cliente.jar 127.0.0.1 João
```

Na janela, digite a mensagem e clique em `Send`. Para sair, feche a janela ou envie `##sair##`.

Matheus Tem Pass