# Modelo 3D do robô no AdvantageScope

Esta pasta é o "Custom Assets Folder" do AdvantageScope. Ela contém a pasta `Robot_Skeleton/`
com o `config.json` do robô. O modelo 3D (`.glb`) ainda não existe: ele vem do CAD do time.

## O que colocar em `Robot_Skeleton/`

- `config.json`: já está pronto (nome, rotações do export do Onshape e lista de componentes vazia).
- `model.glb`: o chassi e tudo que não se move, exportado do CAD em binário glTF (`.glb`).
- `model_0.glb`, `model_1.glb`, ...: uma peça móvel por arquivo, numerada a partir de 0. O número
  é o índice usado no código (`RobotVisualizer.component(0, ...)` usa `model_0.glb`).

Exporte cada peça **na mesma posição em que ela está na montagem**, sem mover a origem, e deixe o
mecanismo na posição inicial (a que o código trata como ângulo ou altura zero).

Depois de exportar, adicione os componentes ao `config.json` na lista `"components"`. O próprio
código gera o trecho correto em `config.generated.json` quando a simulação roda.

## Como o código publica a posição das peças

O código registra cada peça móvel com `RobotVisualizer.component(índice, pose, pontoDeGiro)`, usando
`MechanismPoses` para montar a `Pose3d` a partir do subsistema. Em cada ciclo, o `RobotVisualizer`
publica o array `Pose3d[]` no log, na chave `Visualizer/Components`.

No AdvantageScope:

1. Use **App > Use Custom Assets Folder** e escolha esta pasta (`advantagescope/`).
2. Abra uma aba **3D Field**, arraste a pose do robô e escolha o modelo `Skeleton`.
3. Arraste `Visualizer/Components` para o robô e escolha **Components**.

Mais detalhes estão em `docs/3d-robot.md`.
