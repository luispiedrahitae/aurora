# Rediseño — bitácora de avance

Registro vivo de por dónde va el rediseño. Se actualiza al cerrar cada paso.
Rama de trabajo: `redesign` · Respaldo intocable: `backup/pre-redesign` (2da1f2f) · Nunca tocar `main`.

## Estado actual

**Fase 3 — implementada (2026-11-17).** Todas las pantallas usan el design system Sage;
`checkQuality` y `:androidApp:assembleDebug` en verde con `allWarningsAsErrors`. Pendiente: revisión
visual en dispositivo por el usuario.

**Fase 4 — hecha (2026-11-18).** Checkpoint 3 aprobado el 2026-11-17: guardar simulaciones (sí), botón
"Cargar datos de ejemplo" (sí), comisión de administración mensual sobre el saldo (sí, el usuario
la revisará), Tendencias por semanas de lunes a domingo (interpretado de "hazlo por semanas";
fácil de cambiar a bloques de 7 días).

Hecho: `domain/FundProjection.kt` y `domain/SpendingAnalytics.kt` con 18 tests (cifras del diseño
exactas); tabla `FundSimulation` + migración `1.sqm` (esquema v1 guardado en
`sqldelight/databases/1.db`, verificación de migraciones en verde); escritorio migra BD viejas
(`user_version` 0 = v1); las simulaciones entran en la copia de seguridad.

2026-11-18: repositorio y ViewModel de simulaciones (`ae39275`); gráficos reutilizables (líneas,
barras, barra apilada, tabla) y pantallas Simular fondo → Proyección → Comparar, con tarjeta
"Simular un fondo" y lista de simulaciones guardadas en Fondos (`3ff918f`); Tendencias de gasto
(Más › Planificación) y "Cargar datos de ejemplo" en los estados vacíos de Movimientos y Tendencias
(`028f546`). `checkQuality` verde con 26 tests nuevos.

Decisiones de esta tanda (para revisar): la simulación vive en una sola ruta con sus pasos
internos, así el borrador sin guardar no viaja entre pantallas; "Comparar" elige otra simulación
**guardada** y usa el escenario principal de cada una (moderado o tasa fija); no hay "Guardar
comparación" porque se recalcula al instante de las dos simulaciones. Tendencias: el promedio
diario y las barras cuentan solo el gasto puntual (sin suscripciones, aportes periódicos ni
cuotas), como dice el diseño; el reparto recurrente/puntual y las categorías cuentan todo; solo
moneda base. Al cargar datos de ejemplo se marca la limpieza de arranque como hecha para que no
borre la suscripción, el fondo y el plan de cuotas de ejemplo.

Cierre (2026-11-18): las cuentas de fondos reales pasan a `domain/FundLedger.kt`; Presupuesto usa
`SpendingAnalytics.dailyAllowance` y el Resumen `projectMonthEnd` (antes duplicados); prueba de
migración de escritorio (BD v1 con `user_version` 0 → versión actual sin perder datos). El resto
de la agregación del Resumen se queda en `DashboardViewModel`: ya son funciones puras y probadas,
pero dependen de filas de BD y etiquetas de UI; moverlas es un refactor grande sin cambio visible
y queda en pendientes. `checkQuality` y `:androidApp:assembleDebug` en verde (232 pruebas en
escritorio, 117 en Android).

**Fase 5 — verificación hecha (2026-11-21); entrega lista, a la espera del usuario.**
`checkQuality`, `:androidApp:assembleDebug` y la compilación de escritorio en verde
(232 pruebas en escritorio y 117 en Android, sin fallos ni warnings). 46 commits sobre `backup/pre-redesign`; `redesign` lista para PR hacia `main`
(el merge lo decide el usuario). Ver "Entrega" al final.

- Design system: https://claude.ai/artifact/QdRX1cFzN6aWpb9gnEXy5s
- Pantallas: https://claude.ai/artifact/D5SE4kr7NDM584HCZmj2th

## Fases

| Fase | Estado | Notas |
|---|---|---|
| 0 — Respaldo y ramas | ✅ Hecha (2026-11-16) | `backup/pre-redesign` y `redesign` en el remoto |
| 1 — Auditoría | ✅ Hecha (2026-11-16) | Informe entregado en el chat |
| ⛔ Checkpoint 1 | ✅ Aprobado (2026-11-16) | Decisiones en la tabla de abajo |
| 2 — Estándares | ✅ Hecha (2026-11-16) | Ver "Fase 2 paso a paso" |
| 3 — Design system (Claude Design) | ✅ Hecha (2026-11-17) | ⛔ Checkpoint 2: ✅ aprobado. Falta revisión en dispositivo |
| 4 — Simulaciones | ✅ Hecha (2026-11-18) | ⛔ Checkpoint 3: ✅ aprobado (2026-11-17). Falta revisión en dispositivo |
| 5 — Verificación y entrega | 🟡 Verificación hecha (2026-11-21) | Falta: revisión en dispositivo, fórmula de comisión, borrado Figtree/`PlatformColorScheme.kt`, CI de iOS |

## Fase 2 paso a paso

- [x] `docs/STANDARDS.md` escrito.
- [x] Borrado aprobado: ~140 logs y capturas, 6 carpetas `.impeccable/`, tooling local viejo
      (`.superpowers/`, `.github/hooks/`, `.github/skills/`), 4 fuentes Inter.
- [x] `.gitignore` raíz ignora logs y volcados; `.gitattributes` fuerza LF en scripts.
- [x] Hook de pre-commit en `.githooks/` (activar con `git config core.hooksPath .githooks`).
- [x] Tests sin dependencia JVM movidos de `desktopTest` a `commonTest` (5 archivos).
- [x] Actualización de versiones (ver tabla). `checkQuality` verde con la configuration cache.
- [x] Detekt ahora analiza `shared/` (antes no encontraba fuentes y no revisaba nada). Las 219
      entradas de deuda previa quedaron en `config/detekt/baseline-shared.xml`.
- [x] Repositorios: un archivo por repositorio.
- [x] Cálculo de días del mes unificado en `domain/Dates.kt` (había 6 copias).
- [x] Dos errores de compilación de iOS corregidos (Koin y SHA-256); iOS ahora se compila en
      Windows como parte de `checkQuality`.

Movido a otras fases, donde ese código se reescribe de todos modos:

- **Fase 3 (pantallas):** dividir `FinanceComponents.kt`, los 175 `.dp` literales, pantallas que
  importan tipos de la BD, rutas de navegación como constantes, los 4 usos de APIs de Material
  obsoletas y activar `allWarningsAsErrors`.
- **Fase 4 (modelo de datos, Checkpoint 3):** enums en vez de cadenas para tipos, frecuencias y
  estados (vía adaptadores de columna de SQLDelight); mover a `domain/` los cálculos que hoy viven
  en ViewModels (`fundTotals`, `yieldMinor`, `computeBudgets`, agregación del dashboard); quitar
  los 5 `!!` restantes.

## Fase 3 paso a paso

- [x] Design system en Claude Design: 26 colores (claro y oscuro, contraste verificado), 12 estilos
      de texto, espaciado, radios, sombras, guía de uso y 14 componentes con vista previa (Button,
      Chip, TextField, Card, ListRow, Badge, Table, ProgressBar, LineChart, BarChart, BottomNav,
      TopBar, EmptyState, LoadingState, ErrorState).
- [x] 9 pantallas: Resumen (claro y oscuro), Movimientos, Presupuesto vs. gasto real, Tendencias
      de gasto, Fondos de inversión, Simular fondo, Proyección y Comparar fondos.
- [x] 5 pantallas más (2026-11-17): Cuentas y tarjetas, Nuevo movimiento, Suscripciones,
      Calendario y Más. La barra inferior de todas apunta ya a Cuentas y Más.
- [x] 10 pantallas secundarias (2026-11-17), enlazadas desde Más.
- [x] ⛔ Aprobación del usuario (2026-11-17).
- [x] Tema: tokens de color claro/oscuro, escala tipográfica Caprasimo + IBM Plex (fuentes y
      licencia OFL en `finance_app/licenses/`), radios 6/10/16, espaciado 4–48, preferencia de tema
      Automático/Claro/Oscuro (antes la app forzaba claro). Nombres de acento con mayúscula inicial.
- [x] Componentes: `FinanceComponents.kt` dividido por tema; tarjeta plana con borde, avatares,
      botones, campos, filas de menú/interruptor/radio, segmentado, chips, insignias, avisos y
      estados vacío/carga/error. Detekt ajustado a Compose (ver `config/detekt/detekt.yml`).
- [x] Navegación: barra inferior y rail Sage, cabeceras, rutas en `Routes`.
- [x] Pantallas: Más, Acerca de, Sugerencias, Reportes, Notificaciones, Moneda, Apariencia,
      Seguridad, Copia de seguridad, Bloqueo con PIN.
- [x] Pantallas: Categorías (ahora se pueden renombrar), Suscripciones, Calendario, Movimientos
      (filtro Todos/Ingresos/Gastos y búsqueda desde la barra), formulario de movimiento, Cuentas
      (cupo de tarjeta en barra con corte y pago a la vista), Presupuesto (gasto por día disponible),
      Resumen, Fondos de inversión.
- [x] Funciones largas o complejas divididas (Detekt sin nuevas entradas en la baseline).
- [x] `DESIGN.md` reescrito; las 4 APIs obsoletas reemplazadas; `allWarningsAsErrors` activo.
- [x] Spotless limitado a `src/` (fallaba en Windows al recorrer `build/`). Nota: ese cambio quedó
      dentro del commit `551d084` (refactor) por un error al crear su propio commit.
- [ ] Revisión visual en dispositivo (usuario). La vista previa de escritorio abre bien (captura de
      Movimientos y Más revisadas); no se recorrieron las demás pantallas con datos.

Dirección del diseño: libro contable plano (bordes finos, sin sombras en cards) con la identidad de
la app Sage actual: fondo crema, terracota como color de acción, verde salvia para ingresos y
terracota oscuro para gastos, y títulos en Caprasimo. Texto y cifras en IBM Plex Sans con
numerales tabulares; una cifra principal por pantalla.

- 2026-11-17: primera versión (verde/azul petróleo/naranja, títulos Bricolage) cambiada a pedido
  del usuario por la paleta y la letra de títulos de la app actual.
- 2026-11-17: diseñadas las 5 plantillas que faltaban.
- 2026-11-17: diseñadas, a pedido del usuario, las 10 pantallas secundarias: Categorías, Reportes,
  Apariencia, Moneda, Notificaciones, Seguridad, Copia de seguridad, Bloqueo con PIN, Acerca de y
  Sugerencias. Total en el lienzo: 24 pantallas. Propuestas nuevas a confirmar: selector de tema
  (Automático/Claro/Oscuro) en Apariencia y "Última copia: hace N días" en Copia de seguridad.
- 2026-11-17: ajustes pedidos por el usuario. Categorías: margen entre la línea separadora y las
  subcategorías; "+ Subcategoría", "Renombrar" y "Eliminar" en una sola fila. Apariencia: nombres
  de color con cada palabra en mayúscula inicial ("Oliva Oscuro") y mismo espacio entre colores
  aunque el nombre ocupe dos renglones. **Al implementar:** cambiar también las etiquetas de
  `AccentPreset` en `ui/theme/Accent.kt` a mayúscula inicial por palabra. (Hecho.)
- 2026-11-17, decisiones de implementación: se incluye el selector de tema (el usuario lo vio en el
  diseño y aprobó); "Última copia: hace N días" queda fuera porque la app no guarda esa fecha. La
  biometría no tiene interruptor propio en la app (se ofrece sola si hay PIN), así que Seguridad la
  explica en una tarjeta en vez de mostrar un interruptor sin efecto. El bloqueo añade un botón
  "Entrar" porque el PIN mide de 4 a 8 dígitos y no puede enviarse solo. Las fuentes Figtree y
  `PlatformColorScheme.kt` (color dinámico) quedan sin uso: candidatos a borrar, pendiente de
  aprobación.
- 2026-11-17, cambios de comportamiento introducidos por el diseño (para revisar en dispositivo):
  Movimientos muestra todos los días abiertos (antes solo hoy, el resto plegado); el bloqueo pide
  tocar "Entrar"; la tarjeta de crédito ya no tiene diálogo "Detalle" (todo a la vista); el FAB
  muestra solo "+" (la etiqueta queda como descripción accesible).

## Decisiones

| Fecha | Decisión | Quién |
|---|---|---|
| 2026-11-16 | Los cambios de tooling sin commitear de `main` se commitean en `redesign`, no en `main` | Claude, aprobado en el plan |
| 2026-11-16 | No se migra de stack: se mantiene Kotlin Multiplatform + Compose | Auditoría, aprobado |
| 2026-11-16 | Borrar las 5 categorías de archivos candidatos | Usuario |
| 2026-11-16 | Actualizar Kotlin, Compose y navigation a versiones estables | Usuario |
| 2026-11-16 | Nombre visible de la app: **Sage** (el paquete sigue `com.finanzen`) | Usuario |
| 2026-11-16 | App solo en español; los textos se quedan en el código | Usuario |
| 2026-11-16 | Android Gradle Plugin se queda en 8.13 (la 9 exige otra migración del módulo compartido). Por eso Compose queda en 1.11 y navigation en 2.9: las siguientes exigen AGP 9 | Claude |
| 2026-11-16 | Detekt deja el formato a Spotless y usa línea base para la deuda previa | Claude |
| 2026-11-17 | El diseño nuevo conserva los colores y la letra de títulos (Caprasimo) de la app Sage actual | Usuario |
| 2026-11-16 | Se elimina el target `iosX64` (simulador Intel): Compose 1.12 ya no lo publica | Claude |

## Versiones

| Pieza | Antes | Ahora |
|---|---|---|
| Kotlin | 2.1.0 | 2.4.21 |
| Compose Multiplatform | 1.7.3 | 1.11.1 |
| navigation-compose | 2.8.0-alpha10 | 2.9.2 (estable) |
| lifecycle | 2.8.4 | 2.10.0 |
| SQLDelight | 2.0.2 | 2.4.1 |
| Koin | 4.0.0 | 4.2.2 |
| coroutines / serialization / datetime | 1.10.1 / 1.7.3 / 0.6.1 | 1.11.0 / 1.13.0 / 0.8.0 |
| AGP / Gradle | 8.7.3 / 8.10.2 | 8.13.2 / 8.14.7 |
| biometric | 1.2.0-alpha05 | 1.1.0 (estable) |
| Spotless / ktlint / Detekt | 6.25.0 / 1.4.1 / 1.23.7 | 8.11.0 / 1.8.0 / 1.23.8 |

## Pendientes conocidos (fuera del alcance actual)

- Migrar a AGP 9 (desbloquea Compose 1.12 y navigation 2.10).
- `AndroidAesGcm.kt` y `JvmAesGcm.kt` duplicados (requiere un source set JVM compartido).
- Repositorios bloqueantes llamados en el hilo principal.
- Llevar a `domain/` el resto de la agregación del Resumen (`DashboardViewModel.computeDashboard` y compañía).
- iOS: sin proyecto Xcode; cripto, respaldo, notificaciones y biometría son stubs.

## Cómo verificar

Desde `finance_app/`: `./gradlew checkQuality` (2026-11-16: verde, 195 tests, incluye compilación de Android e iOS).

## Entrega (Fase 5)

**Qué cambió**

- Estándares: `docs/STANDARDS.md`, hook de pre-commit, Detekt analizando `shared/` con línea base,
  `allWarningsAsErrors`, repositorios en un archivo cada uno, tests puros en `commonTest`.
- Versiones estables (tabla "Versiones"); iOS se compila desde Windows dentro de `checkQuality`.
- Design system Sage aplicado a todas las pantallas: tokens de color claro/oscuro, Caprasimo +
  IBM Plex, componentes divididos por tema, preferencia de tema Automático/Claro/Oscuro.
- Simulaciones: proyección de fondos con escenarios y comisiones (guardar, editar, comparar);
  Tendencias de gasto por día/semana/mes; "Cargar datos de ejemplo"; cálculos en `domain/` con
  pruebas; primera migración de BD (`1.sqm`) y prueba de migración de escritorio.

**Qué se eliminó (aprobado):** ~140 logs y capturas, 6 carpetas `.impeccable/`, tooling local viejo,
4 fuentes Inter, target `iosX64`.

**Pendiente del usuario**

1. Revisión visual en dispositivo de las pantallas de las Fases 3 y 4 (claro y oscuro).
2. Revisar la fórmula de comisión de administración mensual (`domain/FundProjection.kt`).
3. Aprobar o no borrar las fuentes Figtree y `PlatformColorScheme.kt` (sin uso).
4. Confirmar el job `ios` del CI en GitHub Actions.
5. Decidir el merge de `redesign` a `main`.

## Cacería de bugs (nov-2026)

Ronda pedida el 2026-11-29: probar cada funcionalidad con escenarios variados y dejar una prueba por
bug. Decisiones del usuario: Presupuestos y Reportes cuentan solo la moneda base; el cambio de
moneda base también reescala suscripciones, inversiones y fondos; sin dependencia ui-test (lo
visual se revisa en código y en el celular).

Antes, en dfa4ab1 (2026-11-22): la cabecera de Ingresos vs gastos ya no se monta, los montos
quedan en una línea y "Ocultar montos" tapa todo el Resumen.

| Bug | Arreglo | Prueba |
|---|---|---|
| Cambiar la moneda base dejaba suscripciones, inversiones y fondos en la moneda y escala viejas | `setAllCurrency` en las 3 tablas | `SettingsRepositoryTest.setBaseCurrencyTambienReescala…` |
| Presupuestos sumaban monedas distintas y tomaban la moneda de la 1.ª fila | `computeBudgets(..., currency)` | `ReportsViewModelTest.presupuestosSoloSuman…` |
| PDF de Reportes: moneda de la 1.ª fila ("USD" sin filas) y totales mezclados | moneda base y filtro | (mismo criterio que arriba) |
| Cuotas sin interés perdían el residuo (100.000 en 3 = 99.999) | la última cuota absorbe el residuo | `InstallmentMathTest.totalNoDivisible…`, `compromisoRestante…` |
| Compra del 31-ene facturaba la cuota de febrero el 1-feb, con fecha futura | cuotas transcurridas según su fecha de cobro | `InstallmentMathTest.cuotaDelMesSolo…` |
| Suscripciones: una copia vieja de la fila cobraba dos veces; un fallo a mitad repetía cobros | releer y cobrar en una transacción (también aportes de inversiones) | `SubscriptionCatchUpTest.runForConUnaCopia…` |
| Gráfico de fondos con tasa negativa: lo aportado salía por encima del gráfico | techo = `FundProjection.peakMinor`; `LineChart` acota | `FundProjectionTest.techoDelGrafico…` |
| `niceTicks` reventaba con NaN y no terminaba con Infinity | guarda de valores no finitos | `NiceTicksTest.valoresNoFinitos…` |
| Calendario: "Neto del día" sumaba monedas | `dayNetMinor` en moneda base | `DayNetTest` |
| Montos en filas (cuentas, categorías, calendario) podían partirse en 2 líneas | `FitText` | revisión en código |
| Tendencias: "Puntuales · 125 movimientos" pasaba a 2 líneas y descuadraba columnas | conteo junto al % | revisión en código |
| Fondos: leyenda de 3 elementos no cabía en pantallas angostas | `FlowRow` | revisión en código |

**Segunda pasada (2026-11-29)**

| Bug | Arreglo | Prueba |
|---|---|---|
| **Resumen: "Saldo total" y patrimonio ignoraban el saldo inicial de las cuentas (movimiento ADJUSTMENT) y los pagos de tarjeta** | `netWorthAt` usa los mismos saldos que Cuentas | `DashboardViewModelTest.saldoTotalYPatrimonio…` |
| Cuotas vencidas solo se registraban al abrir Cuentas (Resumen y Presupuestos no las veían) | `CardCatchUp` al arrancar la app | (lógica ya cubierta por `InstallmentMathTest`) |
| Avisos de corte/pago de tarjeta sonaban solo el primer mes y no se movían al editar la tarjeta | se reprograman al arrancar y al editar | `NextDayOfMonthTest` |
| Cerrar una inversión cuya cuenta se borró perdía el retiro final y guardaba un rendimiento falso | el retiro va a otra cuenta, con la fecha de cierre | `InvestmentContributeTest.cerrarConLaCuentaBorrada…` |
| Fondos: tasa alta + plazo largo desbordaba `Long` (cifras sin sentido) | error de validación | `FundProjectionTest.saldoQueNoCabe…` |
| Una simulación guardada inválida cerraba la app al abrirla, listarla o compararla | abre en el formulario; lista muestra "Revisar"; comparar solo válidas y misma moneda | revisión en código |
| Lista de simulaciones: 6 meses se mostraba "0 años" | `termLabel` | `TermLabelTest` |
| CSV: la fecha era el número interno del día; CSV y PDF con 2 decimales para toda moneda (40.000 COP → 400.00) | ISO y decimales por moneda | `ReportBuilderTest.csvConFecha…` |
| PDF: "Total invertido" sumaba un solo aporte por fondo y mezclaba monedas | aportado − retirado, moneda del reporte | `ReportBuilderTest.pdfTotalInvertido…` |
| Presupuesto: el resumen del mes contaba doble una subcategoría dentro de un padre con presupuesto | `budgetTotals` | `BudgetTotalsTest` |
| Nombres de categoría y "Cupo usado" se partían en varias líneas | `weight` + elipsis / `FitText` | revisión en código |

Revisado sin bugs: `kpiDelta` con periodo anterior en 0, `MovementKind` (incluye ADJUSTMENT),
recordatorio de suscripción con fecha pasada.

**Tercera pasada (2026-11-29)** — decisiones del usuario: borrar una cuota borra la compra
completa; la búsqueda cubre todo el historial.

| Bug | Arreglo | Prueba |
|---|---|---|
| Borrar una cuota: volvía en el siguiente arranque; no había forma de quitar una compra a cuotas | se borra la compra completa (plan + cuotas), con aviso y "Deshacer" | `Phase4ManagementTest.compraACuotasAtrasada…` |
| Compra a cuotas con fecha pasada: las cuotas vencidas aparecían recién al reabrir la app | puesta al día al guardar | (misma prueba) |
| Búsqueda solo en la nota (un gasto sin nota no aparecía) y solo en el mes | nota, subcategoría, categoría y cuenta, sin tildes; todo el historial | `TransactionSearchTest` |
| Cabecera de cada día en Movimientos sumaba monedas | `dayNetMinor` | `DayNetTest` |
| Avisos de tarjeta: apagarlos no cancelaba los programados; borrar/archivar la tarjeta los dejaba sonando | cancelar/reprogramar en Ajustes y Cuentas | revisión en código (el programador es de plataforma) |

Revisado sin bugs: restauración de copia de seguridad (remapeo de ids, incluye fondos y
presupuestos), renombrar y borrar categorías.

**Cuarta pasada (2026-11-29)**

| Bug | Arreglo | Prueba |
|---|---|---|
| Suscripción/aporte mensual: alta el 29-nov con "día 1" cobraba el 29-nov y otra vez el 1-dic | primer cobro en el día del mes elegido | `RecurrenceScheduleTest.primerCobroMensual…` |
| Tasa de ahorro con déficit enorme ("-99900%") no cabía en el anillo | `savingsRateLabel` acota a "<-999%" + `FitText` | `SavingsRateLabelTest` |

Revisado sin bugs: validación del formulario de suscripción/inversión, desglose por categorías,
PIN (hash con sal, bloqueo exponencial). Nota (no es bug de cálculo): los datos de ejemplo usan
rangos pensados en USD, así que en COP salen montos chicos.

**Quinta pasada (2026-11-29)**

| Bug | Arreglo | Prueba |
|---|---|---|
| Transferencia o pago de tarjeta entre cuentas de monedas distintas: 100 USD llegaban como 10.000 COP (solo posible con cuentas de una copia multi-moneda) | destino/origen limitado a la misma moneda + validación | `TransactionSearchTest.transferirSoloA…` |

Revisado sin bugs: cupo usado de tarjeta (deuda + cuotas por facturar), lectura de porcentajes del
formulario de fondos (NaN/Infinity rechazados por el rango), % de rendimiento de inversiones con
aportado 0, regresiones de las pasadas anteriores (260+ pruebas en verde).

**Sexta pasada (2026-11-29)** — barrido de totales que mezclaban monedas

| Bug | Arreglo | Prueba |
|---|---|---|
| Resumen: costo mensual de suscripciones sumaba todas las monedas | filtro por moneda base | `DashboardViewModelTest.costoDeSuscripciones…` |
| Cuentas: totales de efectivo y deuda sumaban cuentas de otras monedas | filtro por moneda base | revisión en código |
| Fondos: "Aportado en tus fondos" sumaba monedas y usaba la del primer fondo | filtro por moneda base | revisión en código |

Barrido final: ya no quedan totales que tomen la moneda "de la primera fila"; los demás usos de
moneda son por cuenta. Ids de notificación sin choques (presupuesto 1M+, corte 2M+, pago 3M+).

**Séptima pasada (2026-11-29): sin bugs nuevos → cacería cerrada.** Revisado: etiquetas de fechas
relativas (hoy/mañana/en N días), comparación de Tendencias con el mes anterior, textos de
comisiones de fondos. Total de la ronda: 34 bugs corregidos en 7 pasadas, más de 260 pruebas en verde.
Pendiente del usuario: instalar el APK (no había celular conectado) y revisar en el dispositivo
lo marcado "revisión en código" (montos en una línea, leyendas, avisos de tarjeta).

Revisado sin bugs: `MoneyField` (solo dígitos, sin ambigüedad de separadores), recordatorios con
fecha pasada (Android los cancela), Tendencias en meses pasados/futuros/vacíos, borrado de
categorías (en cascada).

## Ajustes tras la prueba en el celular (29-nov-2026)

- APK instalado en el S23 (RFCX61H187R).
- Gráfico Ingresos vs gastos (Resumen): se quitó tocar una barra para ver su detalle y "toca de
  nuevo para ver el total". La cabecera muestra solo el total de la pantalla ("Total de 2026" en
  Año, "Total de noviembre" en Mes); en Mes el gráfico sigue centrado en hoy (`scrollToIndex`).
- Selector de mes/año: en Movimientos, Presupuesto, Cuentas, Tendencias, Reportes y Calendario
  pasa a quedar fijo justo debajo del título, a la misma altura que en Resumen (antes iba dentro
  de la lista, debajo de buscador, filtros o avisos; en Calendario, dentro de la tarjeta).
- Ingresos vs gastos: vuelve a poderse tocar una barra para ver las cifras de ese mes (Año) o
  día (Mes); tocarla otra vez vuelve al total. Sin los textos de ayuda ("toca de nuevo…") y
  sin barra preseleccionada: arranca en el total.
- Presupuesto: se quitó la tarjeta "N categorías sin presupuesto" (con su botón Asignar); para
  asignar queda el botón "Nuevo presupuesto".
- Cuentas: el texto de ayuda ("Abre una cuenta para ver sus movimientos…") pasa a un botón de
  información en el título, igual que en Presupuesto (aviso que se abre y cierra).
- Datos de la app: se borraron (copia en `~/.finanzen/phone-backup-2026-11-29/finanzen.db`) para
  cargar los de ejemplo desde Movimientos › "Cargar datos de ejemplo".

## Fondos a plazo fijo con cuota fija (4-dic-2026)

Pedido: poder crear un fondo con nombre como "Semilla" de Bancolombia (plazo fijo y cuota fija).
Decisiones del usuario: el fondo guarda plazo y tasa y muestra su proyección; "Nuevo fondo" y
"Simular un fondo" quedan como dos botones separados, sin conexión entre ellos.

- Datos: migración `2.sqm` (v2 → v3) agrega `termMonths` y `annualRate` a `Investment` (null = sin
  plazo; los fondos existentes no cambian). Esquema v2 congelado en `databases/2.db`. La copia de
  seguridad los incluye; las copias viejas se restauran sin plazo. Consulta aparte `setFixedTerm`
  para no cambiar las firmas de `add`/`update` (baseline de Detekt intacto).
- Dominio: `domain/FundSchedule.kt` — vencimiento (inicio + plazo en meses, recortando fin de mes),
  cuotas vencidas, aportado esperado y saldo al vencer con `FundProjector` (cuota al inicio de cada
  mes, sin comisiones).
- ViewModel: un plazo fijo siempre es aporte mensual el mismo día del inicio; el catch-up deja de
  registrar cuotas al vencer. Al vencer no se cierra solo (hay que poner el monto pagado).
- UI: botones separados, como estaban. Fondos crea con el + flotante de abajo a la derecha (sin fondos abiertos abre "Nuevo fondo"
  directo; con fondos abre una sola hoja con pestañas "Nuevo Fondo | Movimientos" —Nuevo Fondo a la izquierda y por defecto—, en las mismas pastillas que Aportar/Retirar/Cerrar; cambiar de pestaña solo cambia el contenido, con la altura animada, y conserva lo escrito en el formulario), Suscripciones su
  "Nueva suscripción" y el + de Movimientos solo Gasto/Ingreso/Transferencia (se quitaron los chips
  "Suscripción" y "Aporte a fondo" del formulario de movimiento). Al abrirse desde Fondos o
  Suscripciones el formulario no muestra el selector de tipo. El formulario
  ("Nuevo fondo"/"Editar fondo") tiene el interruptor "Plazo fijo con cuota fija" con plazo y tasa
  E.A., y muestra vencimiento y lo que recibirías. La tarjeta del fondo quedó limpia (sin barra
  de avance): solo "cuota N/M" (o "venció") en el subtítulo, como las compras a cuotas. Al
  expandirla, el pie suma la fila "Al vencer ≈" a Inicial/Aportes/Retirado y una línea con
  vencimiento y tasa E.A. (en rojo si va atrasado o ya venció). Datos de ejemplo: fondo "Semilla" de 12 cuotas al 9,5 % E.A.
- Pruebas: `FundScheduleTest` (10), `InvestmentFixedTermTest` (5: guarda plazo, corta al vencer,
  sin plazo igual que antes, editar pone/quita, copia de seguridad) y migración v2 → v3.
  `checkQuality` y `:androidApp:assembleDebug` en verde. Falta la prueba en el celular.

### Botones flotantes con texto (2026-12-07)

- `AddFab` ahora recibe `text` (antes `showLabel`, sin uso): pastilla de 56 dp con "+" y una palabra
  de lo que crea, en la fuente de títulos con el token nuevo `action` (Caprasimo 16 sp: entre el cuerpo y el título de sección para no competir con él; alto fijo 56 dp). Movimientos → "+ Movimiento", Cuentas → "+ Cuenta", Presupuestos → "+ Presupuesto",
  Fondos → "+ Fondo", Suscripciones → "+ Suscripción". TalkBack sigue leyendo la descripción completa
  (`label`, p. ej. "Nuevo fondo, aportar, retirar o cerrar"). Las listas ya reservan `FabClearance` (96 dp).
- Build: `checkQuality` + `:androidApp:assembleDebug` en verde **saltando
  `:shared:compileKotlinIosSimulatorArm64`**: desde hoy Windows (Application Control) bloquea
  `orgjetbrainskotlinbackendkonanenvstubs.dll` de Kotlin/Native en este PC. No es del código; iOS lo valida CI.
- Causa: **Smart App Control** pasó de evaluación a *Encendido* en el reinicio del 2026-12-07 10:37
  (estado 1 en `HKLM\...\CI\Policy`; cero bloqueos antes de hoy). Bloquea la DLL sin firmar que
  Kotlin/Native extrae en cada compilación, y también los `python.exe` que lanza `uv` desde su caché.
  No admite excepciones. Se dejó encendido.
- Decisión: solo se monta Android. `shared/build.gradle.kts` declara `iosArm64`/`iosSimulatorArm64`
  únicamente en un Mac o con `-Pfinanzen.ios=true`; el código de `iosMain` sigue igual y el job `ios`
  de CI (macos-14) no cambia. Ya no hace falta `-x :shared:compileKotlinIosSimulatorArm64`.

### Revisión UI/UX y de textos (2026-12-07)

- Recorrido completo con adb en el celular, con autorización solo para esta revisión. Se capturaron
  23 pantallas y sus hojas, sin guardar, crear ni borrar nada (los saldos quedaron iguales). Análisis
  en `docs/UX_REVIEW_2026-12.md`: reglas transversales, análisis por pantalla con textos
  "Hoy → Propuesto", 5 bugs (B1–B5) y 6 decisiones pendientes.
- Estado: **esperando aprobación** antes de aplicar las tandas T1 (bugs) → T2 (textos) →
  T3 (coherencia) → T4 (layout).
- **T1 (bugs), 2026-12-07:**
  - B5 corregido: los datos de ejemplo creaban los fondos con la primera categoría de gasto
    (Alimentación) y la suscripción con "Streaming". La regla de categorías de sistema
    (`enforceSystemCategories`) ya no es de una sola vez: corre en cada arranque y al sembrar, así que
    repara datos existentes. Prueba nueva: `SystemCategoryInvariantTest`.
  - B3 corregido: elegir el tipo de cuenta ya no cuenta como cambio sin guardar.
  - B2 corregido: `ScreenList(revealTop)` vuelve al inicio al mostrar la ayuda (i), en Cuentas y
    en Presupuesto.
  - B4: no era un bug (cupo usado = deuda + cuotas sin facturar); queda para la tanda de textos.
  - B1 (capa invisible tras cerrar la hoja de Fondos): pendiente de reproducir en el celular.
- **T2 (textos), 2026-12-07, primer bloque:** Movimientos (vacíos que dicen qué filtro o búsqueda
  no encontró nada, "Se repite"), formulario (etiquetas según el tipo: "Cuánto pagas", "Con cuánto
  empiezas", "Próximo cobro"; "Desde/Hacia"; cuotas explicadas en una frase), Cuentas ("Tienes /
  Debes en tarjetas / Te queda", "Saldo" solo se quita bajo cuentas que no son crédito, cupo
  explicado con las cuotas por cobrar: cierra B4), Presupuesto, Suscripciones (costo sin signo ni
  rojo), Fondos (subtítulo con el estado primero, sin el párrafo de ayuda fijo, rendimiento oculto
  hasta escribir el monto de cierre), Simulación, Calendario y Reportes. Tono impersonal y términos
  de bancos (E.A., Conservador/Moderado/Agresivo). Falta: Inicio/Resumen, Tendencias, Categorías y
  Ajustes.
- **T2 (textos), segundo bloque, 2026-12-07:** Inicio, Tendencias, Reportes, Categorías,
  Apariencia, Moneda, Notificaciones ("Recordatorios", en impersonal: "Se avisa…"), Seguridad,
  Copia de seguridad y Acerca de. Con esto T2 queda aplicada salvo los cambios que dependen de
  layout (estado de la meta de ahorro, "% vs año" en dinero, nombres de moneda en español), que
  pasan a T3/T4.
- **Verificación en el celular (2026-12-07, con permiso):**
  - B5, B2 y B3 comprobados en pantalla.
  - B1 no se reproduce: después de cerrar la hoja de Fondos deslizándola y tocar enseguida, el
    toque pasa. Queda cerrado como no reproducible; si vuelve a pasar, anotar los pasos.
  - Arreglos encontrados en la pasada: plan sin empezar decía "Cuota 0 de 12" (ahora "Empieza el
    12 dic."); "Al vencer tendrías ≈" se partía en dos líneas (vuelve a "Al vencer ≈"); el precio
    de cada suscripción y el total de Inicio iban con "-" y en rojo (ahora sin signo, como el total);
    Inicio decía "Costo de este período" (ahora "Lo que pagas este mes/año").
  - Para T3: "Debes en tarjetas -$61.357" y "Deuda -$X" son doble negativo; "Close sheet" en inglés
    para TalkBack; la tarjeta de un fondo muestra "Inicial" ($100) mientras arriba dice $92.300.
- **Segunda pasada en el celular (2026-12-07):** textos que faltaban en Tendencias ("Gastas al día,
  en promedio", "Fijos / Del día a día"), Reportes (mes a mitad de frase: "diciembre de 2026"; el PDF
  conserva "Diciembre 2026"), Moneda, Apariencia y "Añadir" → "Agregar". "Al vencer ≈" verificado en
  una línea. Para T4: Tendencias cuenta el aporte al fondo como gasto fijo ("Inversiones $60.000"),
  lo que el modelo de cierre del mes debe excluir.
- **T3 (coherencia), primer bloque, 2026-12-07:**
  - Deuda sin doble negativo: "Debes en tarjetas $X" y "Deuda $X" sin "-"; si la tarjeta queda con
    saldo a favor dice "A favor".
  - La actividad de Android fija el idioma en español (`attachBaseContext`): con el celular en inglés,
    TalkBack decía "Close sheet" y el selector de fecha y el aviso de huella salían en inglés.
    Verificado: ahora dice "Cerrar hoja".
- **T3, ocultar montos en toda la app (2026-12-07):** el ojo del Resumen ahora tapa las cifras de
  todas las pantallas (`App()` provee `MoneyFormat(masked)`). Con los montos ocultos: color neutro
  (el rojo o verde delataba el signo), TalkBack dice "Monto oculto" y el eje del gráfico de
  Tendencias no rotula cifras. Los campos donde se escribe un monto siguen mostrando lo que se
  teclea. Verificado en Cuentas.
- **T3, controles (2026-12-07):** el tipo de cuenta usa `SegmentedControl` (como Gasto/Ingreso/
  Transferencia). "Crear cuenta", "Guardar presupuesto" y Aportar/Retirar quedan siempre activos: si
  falta algo, al tocarlos se marca el campo ("Escribe un nombre.", "Escribe un límite mayor que 0.",
  "Escribe un monto mayor que 0."). Verificado el aspecto; el toque con el campo vacío no se probó en
  el celular para no arriesgar crear datos.
- **T3, paleta de acentos 20 → 10 (2026-12-07):** quedan Terracota, Oliva, Musgo, Ámbar, Rosa
  Polvo, Vinotinto, Ciruela, Malva, Petróleo y Azul Marino (dos filas de 5). Los retirados se mapean
  al más parecido al leer el ajuste (`AccentPreset.fromKey`): Ocre→Ámbar, Siena y Terracota
  Clara→Terracota, Oliva Oscuro→Oliva, Helecho→Musgo, Arcilla y Burdeos→Vinotinto, Rosa→Ciruela,
  Azul Acero y Azul Pizarra→Azul Marino. Prueba nueva: `AccentPresetTest`. Con esto T3 queda
  completa.
- **T4, cierre del mes (decisión 1), 2026-12-07:**
  - Aportes y retiros de fondos (`investmentId`) dejan de contar como ingreso o gasto en Resumen
    (KPI, categorías, frecuentes, gráfico, meta de ahorro), Tendencias, Presupuesto, el balance y los
    presupuestos del PDF de Reportes, y el neto diario de Movimientos y Calendario.
  - Resumen: tarjeta "Cómo cerró / Cómo va el mes (o año)": Ingresos − Gastos − A tus fondos + De tus
    fondos = Cambio en tus cuentas, calculado del cambio real de todas las cuentas (tarjetas incluidas).
    Bajo "Tu saldo": En fondos · Debes en tarjetas · Patrimonio (solo si hay fondos o deuda).
  - Movimientos y Calendario muestran "Aporte · <fondo>" en color neutro.
  - Pruebas nuevas: `MonthCloseTest` (6): no son ingreso/gasto, el cierre cuadra con el cambio real
    de las cuentas aunque el aporte se pague con tarjeta, patrimonio solo con fondos abiertos, fuera
    de categorías, Tendencias y presupuestos.
  - Efecto con tus datos: en 2026, los gastos pasan de "+550 % vs 2025" a "-4 %" y el ahorro de
    -165 % a 63 %, porque los aportes dejaron de contar como gasto. Verificado el diseño con los
    montos ocultos (no se cambió ese ajuste).
- **T4, tarjeta de fondo (2026-12-07):** la cifra de un fondo abierto es "En el fondo" (aportes −
  retiros, la misma cuenta que "En tus fondos"), no el aporte inicial; el pie suma la fila "En el
  fondo". El historial muestra los 3 movimientos más recientes y "Ver todos (N)" / "Ver menos".
  Verificado en el celular.
- **T4, botón flotante que se encoge (2026-12-07):** al bajar por cualquier lista el botón queda en
  el círculo "+" y deja ver la última fila; al subir o cambiar de pantalla vuelve a mostrar el
  texto. Un solo `NestedScrollConnection` en AppNav provee `LocalFabExpanded`; las hojas no lo
  activan (van en su propia ventana). TalkBack sigue leyendo la etiqueta completa. Verificado en
  Movimientos.
- **T4, hoja de "+ Fondo" con un solo selector (decisión 4), 2026-12-07:** Nuevo · Aportar · Retirar
  · Cerrar en una sola fila (antes Nuevo fondo | Movimientos y, dentro, Aportar/Retirar/Cerrar). Cada
  opción tiene su título ("Aportar a un fondo", "Retirar de un fondo", "Cerrar un fondo"). Fondo y
  monto se conservan al cambiar entre Aportar, Retirar y Cerrar. Verificado en el celular.
- **T4, meta de ahorro y comparación con el año anterior (2026-12-07):** el anillo dice "Vas en X %",
  "Cumpliste tu meta: ahorras X %" o "Gastaste más de lo que ganaste" (antes "Tu ahorro actual:
  -165%"). La comparación de Ingresos/Gastos pasa a dinero cuando supera ±100 % ("$X más que en
  2025"); con montos ocultos no filtra la cifra. Prueba `KpiDeltaTextTest` (3). Build verde e
  instalado; **falta verla en el celular** (el recorrido automático no encontró los textos).
- **T4, monedas en español y "Abrir ajustes" (2026-12-07):** los 149 nombres de `WORLD_CURRENCIES`
  pasan a español, sacados del catálogo del JDK ("Peso colombiano", "Dólar estadounidense"). Las
  instalaciones existentes se renombran una vez (`renameCurrenciesToSpanishIfNeeded`, marca
  `currency_names_es`) con una consulta que solo toca el nombre, para no pisar las tasas de cambio
  guardadas. Prueba `CurrencyNamesTest` (3). En Notificaciones, el aviso "¿No llegan?" lleva el botón
  "Abrir ajustes", que en Android abre los ajustes de notificaciones de la app
  (`rememberOpenNotificationSettings`, expect/actual; null en escritorio e iOS, donde no aparece).
  Build verde; falta verlo en el celular (adb quedó sin autorización).
- **T4, Categorías con "+ Categoría" (2026-12-07):** el formulario fijo de arriba pasa a un botón
  flotante "+ Categoría" que abre el mismo diálogo de nombre que "+ Subcategoría" y "Renombrar"
  (decisión mía: más coherente en esta pantalla que abrir otra hoja). Textos de la revisión: candado
  en lugar del chip "Fija", "La app las usa… No se pueden cambiar.", vacío de ingresos y aviso de
  borrado más corto. Build verde; falta verlo en el celular.
- **T4, "Gastos por categoría" en una sola tarjeta (2026-12-07):** las filas van en una `GroupCard`
  con divisores (antes una tarjeta por categoría). Tocar una fila con subcategorías sigue abriendo su
  desglose. Lo usan Inicio y Análisis (mismo componente). Build verde; falta verlo en el celular.
- **Pendiente de T4:** ver en el celular todo lo de esta tarde desde la meta de ahorro en adelante
  (adb quedó "unauthorized": hay que aceptar la depuración USB en el teléfono).
- **Bug: "Inversiones" aparecía en Gastos por categoría (2026-12-07).** Un aporte sin fondo
  (`investmentId = null`) vuelve a contar como gasto. Dos causas: (1) `TransactionRepository.update`
  borraba siempre `investmentId`, `subscriptionId` e `installmentPlanId`, así que editar y guardar un
  aporte, un cobro de suscripción o una cuota los desvinculaba; ahora se conservan mientras no cambie
  el tipo. (2) "Eliminar fondo" desde su formulario borraba solo el fondo y dejaba sus aportes
  sueltos; ahora hace lo mismo que el borrado desde Archivados (también sus movimientos), y el aviso
  lo dice. Prueba `MovementLinksTest` (3; las 2 de los bugs fallaban antes del arreglo). Los aportes
  que ya quedaron sueltos en el celular no se pueden volver a enlazar solos: queda para decidir con
  el usuario.
- **Bug: los datos de ejemplo creaban gastos en categorías de la app (2026-12-07).** Esta es la causa
  del "Inversiones" que se ve en el celular. `seedDemoTransactions` sorteaba los gastos al azar entre
  todas las categorías de gasto, Inversiones y Suscripciones incluidas, y así dejaba 37 movimientos
  sin fondo ni suscripción. Ahora excluye `RESERVED_CATEGORY_NAMES`. Prueba `DemoDataCategoriesTest`
  (fallaba con 37). Los movimientos ya creados en el celular siguen ahí: se arreglan volviendo a
  cargar los datos de ejemplo (decisión del usuario).
- **Limpieza de gastos sueltos en Inversiones (2026-12-07, decidido por el usuario: borrar).**
  `removeLooseInvestmentExpensesIfNeeded` corre una vez por instalación y borra los gastos de la
  categoría Inversiones (padre o hija) sin fondo, suscripción ni cuotas y sin nota "Aporte:". Respeta
  los aportes de fondos borrados porque llevan esa nota. Prueba `LooseInvestmentExpensesTest`.
  Verificado en el celular: "Inversiones" ya no sale en Gastos por categoría y el Fondo indexado
  conserva sus 25 movimientos.
- **T4, Resumen más compacto (2026-12-07):** Ingresos y Gastos ya no van en dos tarjetas KPI aparte:
  quedan solo en "Cómo va el mes/año", con su comparación ("-5 % vs 2025", o en dinero si pasa de
  ±100 %) bajo cada línea. De tres bloques con los mismos números quedan dos ("Tu saldo" y el
  cierre). Se quitó `KpiTile`. Decisiones mías, a revisar: (1) la fila del periodo no se junta con
  el título, porque en el modo Mes ("‹ diciembre de 2026 ›" + Resumen + pastilla) no cabe en un
  teléfono sin cortar textos; (2) la gráfica "Ingresos y gastos" conserva sus totales, que son
  también donde se leen las cifras de la barra tocada. Verificado en el celular.
- **"Tus cuentas" explica sus barras (2026-12-07):** pie de tarjeta "Cada barra compara el saldo con
  el de la cuenta más grande. En el color de los gastos, lo que debes." (antes una tarjeta con mucha
  deuda salía llena sin explicación). "Ingresos vs gastos" no cambia de escala a propósito: una
  escala que no empiece en cero falsearía las proporciones, y tocar la barra da la cifra exacta.
  Verificado en el celular. **Con esto queda aplicada toda la revisión UX (T1–T4).**
- **Ajustes de Resumen tras la revisión del usuario (2026-12-07):** en "Cómo va el año/mes" la
  comparación va al lado de "Ingresos" y "Gastos", en la misma fila (antes en una fila aparte
  debajo). En "Tu saldo", "Debes en tarjetas" pasa a "Debes". El ojo de "Tu saldo" conserva su área
  táctil de 48 dp pero ocupa solo los 24 dp del ícono: queda al ras del borde derecho y la tarjeta ya
  no tiene el hueco de arriba. Verificado en el celular.
- **Ojo de "Tu saldo" en la fila del saldo (2026-12-07):** a pedido del usuario, el botón para ocultar
  montos pasa de la esquina a la fila de la cifra, centrado con ella y al ras del margen de la
  tarjeta. Es un círculo suave de 40 dp (superficie variante) con el ícono de 20 dp; el área táctil
  sigue siendo de 48 dp sin despegarlo del margen. Verificado en el celular.
- **Ojo de "Tu saldo", más arriba (2026-12-07):** a pedido del usuario, el borde de arriba del círculo
  queda a la altura de la etiqueta "Tu saldo" (antes iba centrado con la cifra y se veía bajo). La
  etiqueta y la cifra van en una columna a su izquierda. Verificado en el celular.
- **Base limpia + datos de ejemplo + comprobación de cierres (2026-12-07):** a pedido del usuario se
  borraron los datos del celular (`pm clear`) y se cargaron los datos de ejemplo. Revisión de
  migraciones: en una instalación nueva todas las de una sola vez se marcan hechas en el primer
  arranque sin datos que tocar, y `loadDemoData` marca `demoDataCleaned`, así que ninguna borra lo
  cargado (lo cubre `DemoDataCloseTest`). Bugs encontrados y corregidos:
  - **El cierre no cuadraba con ajustes de saldo:** "Cambio en tus cuentas" los incluía, pero la
    tarjeta no los mostraba (en 2026 faltaban $262). Nueva línea "Ajustes de saldo" (`adjustmentsMinor`).
    Prueba en `MonthCloseTest`; `DemoDataCloseTest` comprueba los 48 meses y 4 años de los datos de
    ejemplo: cierre = cambio real de las cuentas, meses que suman el año, saldo y patrimonio.
  - **Tema oscuro:** textos e íconos sin color propio fuera de tarjetas (título del periodo, flecha de
    volver, lupa, título del estado vacío) salían en negro. `FinanZenTheme` ahora da `onBackground`
    como color de contenido por defecto.
  - "vs Octubre" → "vs octubre" (el mes va dentro de la frase).
  Verificado en el celular: año 2026 y noviembre cuadran a mano; la suma de Cuentas = Tu saldo; En
  fondos = suma de los fondos.
- **Montos sin decimales por defecto + campo de monto a la izquierda (2026-12-07):** a pedido del
  usuario, en toda la app los montos se ven redondeados a la unidad ("$102,464"); nuevo interruptor
  "Mostrar decimales" en Más › Moneda (setting `ui.show_decimals`, apagado por defecto). Solo cambia
  cómo se ven: lo guardado y los campos de monto (que siguen aceptando centavos) no cambian.
  `MoneyFormat.showDecimals` redondea la mitad lejos de cero; un `format(decimals = …)` explícito lo
  ignora. Pruebas en `MoneyFormatTest`. El campo de monto (`MoneyField`) pasa de alineado a la
  derecha a la izquierda, como el resto de los campos. Verificado en el celular.
- **COP y tema claro por defecto (2026-12-07):** a pedido del usuario, una instalación nueva arranca
  siempre en COP (antes se deducía del país del teléfono, con USD si no había coincidencia) y en tema
  claro (antes "Automático"). Ambos se cambian en Más › Moneda y Más › Apariencia. `systemCountryCode`
  y `COUNTRY_TO_CURRENCY` quedan sin uso en el sembrado (no se borraron). Pruebas: `FinanzenDbTest`
  (COP aunque el teléfono sea de EE. UU.; sin tema elegido → claro); tres pruebas que asumían USD
  como moneda inicial ahora la fijan explícitamente. En el celular se pasó la base de USD a COP desde
  Moneda: el cambio trunca los centavos de cada movimiento (comportamiento existente de
  `setBaseCurrency`), así que los totales variaron unos pesos; el cierre sigue cuadrando.
- **2026-12-08 · Resumen: sin línea de ajustes, Gastos en %, sin "Tus cuentas".** Por pedido del
  usuario: el cierre ya no muestra "Ajustes de saldo" (siguen entrando en "Cambio en tus cuentas"; la
  diferencia queda como aproximación, sobre todo con los montos redondeados). La comparación de Gastos
  en "Cómo va el año/mes" siempre va en porcentaje (`deltaText(..., alwaysPct = true)`), aunque pase
  de ±100 %; Ingresos conserva el paso a dinero. Se quitó la tarjeta "Tus cuentas" del Resumen
  (`AccountBalanceBars` queda sin uso, no se borró). Prueba: `KpiDeltaTextTest.gastosSiempreVaEnPorcentaje`.
  Build verde y verificado en el celular (Año 2026: Gastos "+207 % vs 2025", sin línea de ajustes ni "Tus cuentas").
- **2026-12-08 · Resumen: sin "Cambio en tus cuentas".** El usuario pidió quitarlo porque no se
  entendía. La tarjeta "Cómo va el año/mes" queda con Ingresos, Gastos y, si hubo, A tus fondos / De
  tus fondos. `accountsChangeMinor` sigue en `DashboardData` (las pruebas de cierre lo usan). Build
  verde y verificado en el celular.
- **2026-12-08 · Resumen: línea "Fondos".** "A tus fondos" y "De tus fondos" se unen en una sola línea
  "Fondos" con el neto (retiros − aportes): negativa cuando aportaste más de lo que sacaste. Verificado
  en el celular (2026: Fondos −$1.300).
- **2026-12-08 · "Fondos" en positivo.** El usuario lo pidió porque esa plata sigue siendo suya: la
  línea muestra aportes − retiros (+ al aportar, − si sacaste más de lo que metiste). Verificado en el
  celular (2026: Fondos +$1.300).
