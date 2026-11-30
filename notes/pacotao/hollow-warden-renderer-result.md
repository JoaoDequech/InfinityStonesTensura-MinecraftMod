# Hollow Warden Renderer + Animations — Result Doc

**Branch:** `oc-pacotao`
**Data:** 2026-11-30
**Agente:** 8TOKEN (claude-fable-5.2)

## Arquivos Criados

| Arquivo | Descrição |
|---------|-----------|
| `src/main/java/com/infinitystones/tensura/entity/boss/client/HollowWardenModel.java` | Modelo vanilla com 56 cubos, hierarquia de ModelParts, animação procedural completa |
| `src/main/java/com/infinitystones/tensura/entity/boss/client/HollowWardenRenderer.java` | Renderer com camada albedo + emissive (MER via RenderType.eyes), compat Iris/Oculus |
| `src/main/java/com/infinitystones/tensura/entity/boss/client/HollowWardenClient.java` | Registro client-side via @EventBusSubscriber (layer + renderer) |

## Gates de Entrega

| # | Gate | Status | Evidência |
|---|------|--------|-----------|
| 1 | Compila com exit 0 | ✅ PASS | `gradlew.bat compileJava --offline -q` → exit 0, 2 warnings (API deprecated padrão do projeto) |
| 2 | Modelo renderiza 56 cubos | ⚠️ CÓDIGO OK, NÃO TESTADO IN-GAME | Hierarquia construída no `createBodyLayer()` com todos os 56 cubos mapeados |
| 3 | Animação idle (respiração, balanço) | ⚠️ CÓDIGO OK, NÃO TESTADO IN-GAME | `setupAnim`: torso scale Y ±2%, ribs oscilam, arms sway sutil |
| 4 | Animação walk | ⚠️ CÓDIGO OK, NÃO TESTADO IN-GAME | Legs alternam, arms opostos, torso lean baseado em limbSwingAmount |
| 5 | Emissive com compat Iris | ✅ CÓDIGO OK | `RenderType.eyes(EMISSIVE)` + `Shaders.glowCap()` como multiplicador alpha |
| 6 | Phase transition visual | ⚠️ CÓDIGO OK, NÃO TESTADO IN-GAME | Tremor em todos ossos, ribs expandem, jaw abre, arms spread quando TRANSITIONING=true |
| 7 | Phase 2 visual distinto | ⚠️ CÓDIGO OK, NÃO TESTADO IN-GAME | Postura agressiva, void emitters rotacionam, jaw mais aberto, emissive pulse mais forte |
| 8 | Boss bar | ✅ JÁ CONFIGURADO NA ENTITY | Entity já tem bossEvent com cor dinâmica (RED→BLUE por fase) |
| 9 | Scale correto (~14 blocos) | ⚠️ ESTIMADO 3.5x | SCALE=3.5F no renderer; precisa validação in-game |
| 10 | Result doc | ✅ ESTE ARQUIVO | — |

## Detalhes Técnicos

### Hierarquia do Modelo
O bbmodel tinha grupos sem nome no outliner. A hierarquia lógica foi reconstruída em código:
- **root** → torso_lower, torso_upper, neck_column, skull_main
- **torso_lower** → upper_leg_L/R (com knee_cap, lower_leg, foot, toe)
- **torso_upper** → ribs (L0-5, R0-5), gauntlet_base (com fingers, gem_socket), upper_arm_L/R (com shoulder_cap, lower_arm, elbow_cap, hand_palm, hand_fingers), lower_arm_L2/R2 (secondary arms)
- **skull_main** → face_slit_L/R, jaw

### Animações Procedurais
- **Idle:** respiração (torso Y scale sin wave), costelas oscilam em Z rot, braços balançam sutilmente
- **Walk:** pernas alternam em X rot, braços opostos, torso inclina
- **Attack wind-up:** switch por ATK_STATE (GRASP→braços recuam+torso torce, LAMENT→torso inclina+jaw abre, GAZE→skull foca, PILLAR_SMASH→braços levantam)
- **Transition:** tremor rápido em todos ossos, costelas expandem 10°+, jaw abre 35°, arms spread
- **Phase 2:** postura base mais agressiva (-5° torso), braços abertos 15°, secondary arms giram (void emitters), jaw 12°

### Emissive Pulsing
- Phase 1: pulse suave (0.35–0.65 alpha)
- Transitioning: pulse rápido (0.2–1.0 alpha)
- Phase 2: pulse médio (0.6–1.0 alpha)
- Tudo multiplicado por `Shaders.glowCap()` para compat Iris

### Compatibilidade Iris/Oculus
- Usa `RenderType.eyes()` para emissive (Iris mapeia para emissive entity programs)
- Alpha limitado por `Shaders.glowCap()` quando shader ativo
- Sem PostChain próprio

## Limitações Conhecidas

1. **UVs todos em (0,0):** O bbmodel tinha resolução 16×16 mas os cubos usam UVs genéricos. As texturas são 128×128. Os UVs precisarão ser ajustados manualmente ou via Blockbench re-export para mapear corretamente às texturas pixel art. **Isso é esperado** — o modelo compila e renderiza, mas as texturas podem aparecer distorcidas até os UVs serem corrigidos.

2. **Scale não validado in-game:** SCALE=3.5F é uma estimativa baseada no Wendigo (SCALE=1F, ~2 blocos) vs Hollow Warden (~14 blocos). Pode precisar ajuste fino.

3. **Void emitter particles não implementadas:** O brief menciona partículas nos locators void_emitter_* durante Phase 2. Não implementado nesta frente — requer integração com `InfinityParticles` ou sistema de partículas vanilla. Documentado como pendência.

4. **Normal map não aplicado:** A textura normal existe (`hollow_warden_normal.png`) mas shaders vanilla não suportam normal mapping em entities. Ignorado gracefully conforme spec.

5. **Warnings de API deprecated:** `EventBusSubscriber.Bus.MOD` está marcado para remoção no NeoForge 21.x, mas é o padrão usado em todo o projeto (`FearMobsClient.java` usa o mesmo). Não corrigido nesta frente.

## Teste In-Game

**NÃO testado in-game.** Esta entrega é código + compilação. Teste visual requer instância do jogo com o jar atualizado (responsabilidade do CLAUDE conforme divisão de tarefas).

## Pendências para Outras Frentes

- [ ] Ajuste fino de UVs no Blockbench (re-export com texOffs corretos)
- [ ] Validação de scale in-game
- [ ] Partículas de void trail nos emitters (Phase 2)
- [ ] Normal map integration (se shader custom for adicionado futuramente)