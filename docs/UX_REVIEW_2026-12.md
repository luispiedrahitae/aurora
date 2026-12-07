# Revisión UI/UX y de textos: Sage (diciembre 2026)

Hecha el 2026-12-07 sobre la rama `redesign` (commit 83c88dd), con capturas reales del celular
(tema claro, acento Azul Marino) y los textos del código para los estados que no se veían con los
datos actuales (presupuestos con datos, bloqueo, simulación, cuotas, vacíos).

**Criterios:** claridad, jerarquía, poca carga cognitiva, consistencia entre pantallas, accesibilidad
(TalkBack y contraste) y un tono cercano: tuteo, frases cortas, sin jerga financiera innecesaria.
Todo respeta el design system Sage: los tokens de `ui/theme/` y los componentes de `ui/components/`.

---

## 1. Resumen ejecutivo

La app ya tiene una base visual sólida y coherente: tipografía Caprasimo en los títulos, tarjetas
crema, un solo color de acento y botones flotantes con texto. Los problemas no son de estética sino
de **ruido y coherencia**:

1. **Textos de ayuda fijos y gestos ocultos.** Hay párrafos permanentes como "Toca un fondo para ver
   sus aportes; mantén pulsado para editarlo…" o "Abre una cuenta para ver sus movimientos…". Ocupan
   espacio en cada visita y enseñan gestos que nadie descubre solo (mantener pulsado, deslizar).
2. **Signos y colores que asustan.** Un costo mensual se muestra como "-$X" en color de gasto. Los
   aportes a un fondo salen en rojo con signo menos, aunque son ahorro. "Rendimiento (-100%)" aparece
   antes de escribir nada.
3. **El modo "ocultar montos" solo funciona en Resumen.** Las otras pantallas siguen mostrando todo.
4. **La marca y la ambigüedad se cuelan en las frases.** Por ejemplo, "Sage registra el aporte solo
   cada vez que toque": "solo" se puede leer como "únicamente" o como "automáticamente".
5. **Controles distintos para lo mismo.** Para elegir un tipo hay chips con borde en Nueva cuenta y
   pastillas (SegmentedControl) en Nuevo movimiento. La hoja de Fondos apila dos SegmentedControl
   idénticos.
6. **Botones principales apagados sin explicación.** "Crear cuenta", "Guardar presupuesto" y
   "Confirmar aporte" aparecen grises y no dicen qué falta.
7. **Textos de TalkBack en inglés.** La capa oscura de las hojas se anuncia como "Close sheet" y la
   manija como "Drag handle".

### Bugs encontrados durante el recorrido

| # | Dónde | Qué pasa |
|---|---|---|
| B1 | Hoja de + Fondo | Al cerrarla deslizando hacia abajo quedó una capa invisible ("Close sheet" a pantalla completa) que bloqueó todos los toques hasta pulsar Atrás. Hay que reproducirlo. |
| B2 | Cuentas, botón (i) | El aviso se inserta como primer elemento de la lista. Como la lista conserva su posición, queda arriba, fuera de la vista, y parece que el botón no hace nada. En Presupuesto sí se ve. |
| B3 | Nueva cuenta | Cambiar solo el tipo (Efectivo → Crédito), sin escribir nada, ya hace salir "¿Descartar cambios?". |
| B4 | Tarjeta de crédito | **No es bug:** "Cupo usado" = deuda + cuotas aún sin facturar (`CreditActions`), y la barra sí cambia a color de exceso al pasar el 100 %. Falta explicarlo: pasa a textos ("Usaste $X de $Y · incluye cuotas por cobrar"; si se pasa, "Pasaste tu cupo por $Z"). |
| B5 | Aportes a fondos | Un aporte aparece con categoría "Alimentación" en Movimientos y en Calendario (allí sin el nombre del fondo), y Tendencias lo cuenta como gasto recurrente. Puede ser un dato mal clasificado, pero la app debería usar siempre la categoría del sistema "Inversiones". |

### Tandas propuestas (por prioridad)

| Tanda | Contenido | Riesgo |
|---|---|---|
| **T1. Bugs** | B1 a B5 | Medio. Cada uno con prueba de regresión cuando aplique. |
| **T2. Textos** | Todas las tablas "Hoy → Propuesto" de este documento | Bajo |
| **T3. Coherencia** | Signos y colores, modo oculto en toda la app, TalkBack en español, selectores iguales, botones que explican qué falta | Medio |
| **T4. Layout** | Encabezado de Resumen, lista de categorías, tarjeta de fondo, historial de aportes, hoja de Fondos de un solo nivel, botón flotante que se encoge al deslizar | Medio-alto |
| **Decisiones tuyas** | Ver la sección 4 | — |

---

## 2. Reglas transversales (aplican a todas las pantallas)

1. **Ayuda bajo demanda, no fija.** Ningún párrafo de instrucciones permanente. Si hace falta, va
   detrás del botón (i) (patrón que ya existe en Presupuesto) o como acción visible.
2. **Gestos con alternativa visible.** Todo lo que hoy pide "mantén pulsado" o "desliza" también
   aparece como botón dentro de la tarjeta expandida (Editar, Archivar, Eliminar). Los textos dejan
   de mencionar gestos.
3. **Signos.**
   - El signo menos y el color de gasto se usan solo en listas de movimientos.
   - Los totales de costos ("Costo mensual") van sin signo y en color de texto normal.
   - Los aportes a fondos van en color neutro, porque mueven tu dinero y no lo gastan.
4. **Mayúsculas a mitad de frase:** "los movimientos de diciembre de 2026", no "de Diciembre 2026".
5. **La marca, solo donde es la marca.** "Sage" aparece en Acerca de, en el bloqueo y en los permisos
   del sistema. En las frases de ayuda se habla de la app sin nombrarla.
6. **"Solo" ambiguo:** cuando significa automáticamente, se escribe "automáticamente".
7. **Botón principal siempre activo.** Si falta algo, al tocarlo se marca el campo con su error.
   Los mensajes ya existen ("Escribe un monto mayor que 0.", "Elige una categoría.").
8. **Un solo control para elegir un tipo:** `SegmentedControl`. Nunca dos apilados con el mismo
   aspecto.
9. **TalkBack en español:** "Cerrar hoja" y "Arrastrar para ajustar". Cuando el texto visible es
   corto, el `contentDescription` lleva la versión completa.
10. **Placeholders** con ejemplos reales y cortos ("Ej.: Nequi"), nunca la instrucción repetida de
    la etiqueta.

---

## 3. Análisis por pantalla

### 3.1 Resumen

**Problemas detectados**
- El periodo ocupa dos filas: el chip "Año" y otra fila "< 2026 >". Son unos 100 dp fijos antes del
  contenido.
- La tarjeta "Saldo total" tiene mucho aire vacío y el ojo es el único control.
- Chips como "+550 % vs 2025": un porcentaje extremo sin contexto no ayuda a decidir nada.
- "Costo de este período" es vago.
- La meta de ahorro muestra "-165%" en el anillo y "Tu ahorro actual: -165%": un porcentaje negativo
  de ahorro es difícil de entender.
- En "Saldos por cuenta" las barras no dicen qué miden. La tarjeta de crédito sale llena sin explicar
  por qué.
- "Gastos por categoría" usa una tarjeta por categoría, cada una con chevron: 8 tarjetas pesadas.
- "Ingresos vs gastos": cuando un mes domina, las otras barras quedan diminutas.

**Mejoras propuestas (UI + textos)**
- Unir el periodo en una fila: `< 2026 >` con el selector Mes/Año como pastilla pequeña a la derecha
  del título, en vez de una fila propia.
- Tarjeta de saldo más compacta: el monto y debajo Ingresos / Gastos en la misma tarjeta (hoy son
  tres tarjetas).
- Comparación en lenguaje natural y en dinero: "Gastaste $X más que en 2025".
- Meta de ahorro: cuando el ahorro es negativo, no mostrar un porcentaje; mostrar un mensaje.
- Gastos por categoría: una sola tarjeta con filas separadas por divisor. El detalle se abre al tocar
  la fila.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| SALDO TOTAL | Tu saldo |
| Ocultar montos / Mostrar montos | Ocultar montos / Mostrar montos (sin cambio, pero aplica a toda la app) |
| -5 % vs 2025 | 5 % menos que en 2025 |
| +550 % vs 2025 | $X más que en 2025 (cifra en dinero si el % pasa de 100) |
| Suscripciones · Costo de este período | Suscripciones · Lo que pagas este año / este mes |
| META DE AHORRO · 20 % · Tu ahorro actual: -165% | Meta de ahorro · 20 %, con estado: "Vas en 12 %" o, si es negativo, "Este año gastaste más de lo que ganaste" |
| Saldos por cuenta | Tus cuentas (barra = parte de tu saldo total; crédito = cupo usado, con leyenda) |
| Ingresos vs gastos · Total de 2026 | Ingresos y gastos · En 2026 |
| Gastos más frecuentes · 16 veces | Lo que más repites · 16 veces |

**Recomendaciones adicionales**
- En "Ingresos y gastos", usar una escala que no aplaste los meses normales, o marcar el mes atípico
  con su valor encima de la barra.

### 3.2 Movimientos

**Problemas detectados**
- El aporte a un fondo se muestra con un avatar "A" y la categoría "Alimentación" (bug B5).
- La etiqueta "Periódico" no es natural.
- El total del día se repite cuando ese día tiene un solo movimiento.
- La cuenta se trunca ("Tarjeta de Cr…") mientras la categoría ocupa el espacio.
- El vacío con filtro dice "Prueba con otra búsqueda…" aunque no hay ninguna búsqueda activa.
- La búsqueda promete "Nota", pero el formulario no tiene campo de nota: la nota es el nombre de la
  subcategoría.

**Mejoras propuestas**
- Total del día solo cuando hay 2 o más movimientos.
- Subtítulo en orden de importancia: categoría · cuenta. La marca de repetición pasa a ser un ícono
  pequeño, con descripción para TalkBack.
- Vacío contextual según el filtro activo.
- Placeholder de búsqueda acorde con lo que realmente busca.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Periódico | Se repite (ícono ↻ + texto en TalkBack) |
| Sin resultados · Prueba con otra búsqueda, otro filtro o cambia de mes. | Con filtro: "No tienes ingresos en diciembre". Con búsqueda: "Nada coincide con «texto»" |
| Sin movimientos · Usa el botón + para registrar tu primer movimiento. | Aún no hay movimientos · Toca + Movimiento para registrar el primero. |
| Nota, categoría o cuenta | Busca por categoría o cuenta |
| Movimiento eliminado · Deshacer | (sin cambio) |
| Compra a cuotas eliminada (N cuotas) | Se eliminó la compra y sus N cuotas |

### 3.3 Hoja "Nuevo movimiento" (Gasto / Ingreso / Transferencia)

**Problemas detectados**
- La hoja es limpia, pero el "+" junto a Subcategoría no tiene texto visible y no se entiende.
- "Cuenta origen / Cuenta destino" suena a banco.
- Con tarjeta de crédito aparece un párrafo de 3 líneas sobre las cuotas.
- Hay errores técnicos como "Recurrencia inválida.".
- "Crea una cuenta primero (pestaña Cuentas)." menciona la navegación en vez de ofrecer la acción.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Selecciona categoría / subcategoría | Elige una categoría / Elige una subcategoría (opcional si no es obligatoria) |
| (botón +) Nueva subcategoría | Igual en TalkBack; tooltip visible "Nueva" |
| Cuenta origen / Cuenta destino | Desde / Hacia |
| Selecciona destino | Elige la cuenta |
| Necesitas al menos dos cuentas para transferir. | Para transferir necesitas dos cuentas. + botón "Crear cuenta" |
| Crea una cuenta primero (pestaña Cuentas). | Primero crea una cuenta. + botón "Crear cuenta" |
| Se registrará la cuota 1 ($X) este mes. Las próximas N cuotas se agregan automáticamente cada mes hasta completar el plan, con el interés de tu tarjeta. | Este mes pagas la cuota 1 de N ($X). Las demás se registran solas cada mes, con el interés de tu tarjeta. |
| Máximo 48 cuotas; se usará 48. | Hasta 48 cuotas. |
| Recurrencia inválida. | Revisa cada cuánto se repite. |
| Origen y destino deben ser distintos. | Elige dos cuentas diferentes. |
| Origen y destino deben tener la misma moneda. | Las dos cuentas deben estar en la misma moneda. |
| ¿Eliminar este movimiento? · Esta acción no se puede deshacer. | ¿Eliminar este movimiento? · No podrás recuperarlo. |

### 3.4 Cuentas

**Problemas detectados**
- El botón "+ Cuenta" tapa el monto y el chevron de la tercera tarjeta sin deslizar, porque el
  botón ahora es más ancho.
- Cada cuenta repite su tipo como subtítulo ("Efectivo / Efectivo", "Ahorros / Ahorros") y pone
  "Saldo" bajo cada monto.
- Al expandir una cuenta, el saldo sale otra vez y "Editar" es la única acción visible. Archivar
  solo funciona deslizando.
- (i): el aviso no se ve (bug B2) y enseña gestos ocultos.
- Tarjeta de crédito: las cifras no cuadran (bug B4).
- "Te queda neto" es correcto pero suena contable.

**Mejoras propuestas**
- Subtítulo solo cuando aporta: el tipo si el nombre no lo dice, o "Sin movimientos este mes".
  Quitar "Saldo" debajo de cada monto. En las tarjetas de crédito, el monto ya se lee como deuda.
- Tarjeta expandida: los movimientos del mes y una fila de acciones con texto: Editar · Archivar.
- Botón flotante: que se encoja a solo "+" al deslizar, como en las guías de Material.
- Cupo excedido: barra en color de alerta y aviso "Pasaste tu cupo por $X".

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| SALDO EN CUENTAS | Tienes |
| Deuda en tarjetas | Debes en tarjetas |
| Te queda neto | Te queda |
| Ahorros · Ahorros · Saldo | Ahorros (sin subtítulo repetido, sin "Saldo") |
| Sin movimientos este mes | (sin cambio) |
| Abre una cuenta para ver sus movimientos de este mes. Mantén pulsado para editarla; desliza para archivarla. | Toca una cuenta para ver sus movimientos del mes y editarla. |
| Cupo usado · $X de $Y | Usaste $X de $Y |
| Corte el día 20 · pago el día 5 | Corte el 20 · pagas el 5 |
| Sin fechas de corte ni pago | Sin fecha de corte ni de pago |
| Pagar tarjeta · Se transferirá $X desde la cuenta elegida para saldar tu tarjeta. Las cuotas pendientes… | Pagar tarjeta · Pasamos $X desde la cuenta que elijas y tu tarjeta queda en cero. Las cuotas que faltaban dejan de cobrarse. |
| Confirmar pago | Pagar $X |
| ¿Eliminar "X"? · Se eliminarán también sus movimientos y planes de cuotas asociados. Esta acción no se puede deshacer. | ¿Eliminar "X"? · También se borran sus movimientos y compras a cuotas. No podrás recuperarlos. |
| Sin cuentas · Crea tu primera cuenta para empezar a registrar movimientos. | Aún no tienes cuentas · Crea una para empezar a registrar tus movimientos. |

### 3.5 Hoja "Nueva cuenta"

**Problemas detectados**
- El tipo se elige con chips con borde, distintos del SegmentedControl del resto de la app, y la
  hoja tiene otros márgenes.
- "Crear cuenta" aparece apagado sin decir qué falta.
- Cambiar el tipo hace saltar "¿Descartar cambios?" (bug B3).
- Crédito: "Fecha de corte" pide en realidad un número de día, y "Tasa de interés mensual (%)"
  con "0,0" es técnico.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Tipo (chips) | SegmentedControl: Efectivo · Débito · Ahorros · Crédito |
| Ej.: Cuenta nómina | Ej.: Nequi, Bancolombia |
| Monto inicial | ¿Cuánto tiene hoy? |
| Cupo | Cupo total |
| Fecha de corte · Día del mes (1–31) | Día de corte · Ej.: 20 |
| Fecha de pago · Día del mes (1–31) | Día de pago · Ej.: 5 |
| Tasa de interés mensual (%) · Escribe un número, por ejemplo 2,5 | Interés mensual (opcional) · Lo encuentras en tu extracto. Ej.: 2,1 % |
| Ya existe una cuenta con ese nombre. | Ya tienes una cuenta con ese nombre. |
| ¿Descartar cambios? · Lo que escribiste en este formulario no se guardará. | ¿Salir sin guardar? · Perderás lo que escribiste. · [Seguir editando] [Salir] |

### 3.6 Presupuesto

**Problemas detectados**
- Vacío con dos llamadas a la acción iguales: el botón "Asignar presupuesto" y el botón flotante
  "+ Presupuesto".
- Se usan tres verbos para lo mismo: asignar, nuevo y guardar.
- Al abrir la hoja ya viene elegida una categoría (Alimentación) aunque no la elegiste.
- "Por día, N días" se lee raro.

**Mejoras propuestas**
- En el vacío, ocultar el botón flotante y dejar solo el botón del estado vacío, o al revés, pero
  no los dos. Recomiendo dejar solo el flotante y quitar el botón del estado vacío.
- La categoría empieza vacía: "Elige una categoría".

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Sin presupuestos · Asigna un límite mensual a una categoría para ver cuánto te queda. | Aún no tienes presupuestos · Ponle un límite al mes a una categoría y te diremos cuánto te queda. |
| Asignar presupuesto | (se quita; queda + Presupuesto) |
| Crea categorías de gasto para asignarles presupuesto. · Ir a Categorías | Primero crea una categoría de gasto. · Crear categoría |
| Cada categoría mantiene el mismo límite mes a mes. Editarlo solo afecta desde ese mes en adelante. | El límite se repite cada mes. Si lo cambias, aplica desde este mes. |
| Gastado este mes · de $X presupuestados | Gastaste $Y de $X |
| Te quedan / Te pasaste por | Te quedan $Z / Te pasaste $Z |
| Por día, N días | Puedes gastar $W al día durante N días |
| Hoy, último día | Hoy es el último día del mes |
| Límite del mes | Límite al mes |
| ¿Quitar presupuesto de "X"? · La categoría dejará de tener límite mensual desde este mes. | ¿Quitar el límite de "X"? · Desde este mes ya no tendrá límite. |

### 3.7 Más

**Problemas detectados**
- La lista está bien organizada.
- "Fondos de inversión" es largo: en la pantalla y en el menú basta "Fondos".
- "Copia de seguridad" usa el ícono de descarga, que se confunde con Reportes.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Planificación | Planear |
| Fondos de inversión | Fondos |
| Tendencias de gasto | Tendencias |
| Copia de seguridad | Copia de seguridad (ícono de nube o escudo, distinto de Reportes) |
| Acerca de Sage | Acerca de Sage (sin cambio) |
| Sugerencias | Enviar sugerencias |

### 3.8 Suscripciones

**Problemas detectados**
- "COSTO MENSUAL -$X" lleva signo menos y color de gasto en un costo: es un doble negativo.
- "Cada cobro se registra solo en Movimientos": "solo" es ambiguo.
- La fila se trunca en la cuenta ("Tarj…") mientras repite "Miércoles 6 ene. · en 30 días".
- La ayuda fija enseña gestos ("desliza a la izquierda para cancelarla").

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| COSTO MENSUAL · -$X | Pagas al mes · $X (sin signo, color normal) |
| $Y al año en 1 suscripción. Cada cobro se registra solo en Movimientos. | $Y al año en 1 suscripción. Cada cobro se anota automáticamente en Movimientos. |
| Próximo cobro | Próximo cobro (sin cambio) |
| Miércoles 6 ene. · en 30 días · Tarjeta de Débito | En 30 días · mié 6 ene · Débito |
| Las demás | Después |
| Toca una suscripción para cambiar el monto o el día de cobro; desliza a la izquierda para cancelarla. | (se quita; Editar y Cancelar dentro de la suscripción) |
| Sin suscripciones · Añade una y cada cobro se registrará solo en Movimientos. | Aún no tienes suscripciones · Agrega una y sus cobros se anotarán automáticamente. |
| Periódica / Semanal / Anual / Cada N días | Se repite · Cada semana · Cada año · Cada N días |
| Suscripción eliminada | Suscripción cancelada |

### 3.9 Hoja "Nueva suscripción"

**Problemas detectados**
- "Fecha" no dice de qué es.
- "Día del mes (1–31)" viene en 1 y contradice la fecha elegida (7).
- "Cada X días" es jerga.
- La etiqueta "Nombre de la suscripción" es larga.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Nombre de la suscripción · Ej.: Netflix | Nombre · Ej.: Netflix |
| Monto | Cuánto pagas |
| Fecha | Próximo cobro |
| Se repite · Un día del mes / Cada X días | Se repite · Cada mes / Cada cierto número de días |
| Día del mes (1–31) = 1 | Se toma de "Próximo cobro". El campo se quita en el modo mensual. |
| Cada cuántos días | Cada cuántos días · Ej.: 15 |
| Debe ser un día entre 1 y 31 | Elige un día entre 1 y 31 |

### 3.10 Fondos

**Problemas detectados**
- El párrafo de ayuda fijo, de 2 líneas, aparece en cada visita y enseña gestos ocultos.
- La cifra principal de cada tarjeta es "Inicial $X" y no lo que tiene el fondo: engaña.
- Al expandir un fondo se ven todos sus aportes (14 filas), cada uno con su botón de papelera:
  14 acciones destructivas a un toque.
- Los aportes salen con signo "-" y color de gasto, aunque son ahorro.
- El subtítulo se trunca justo en la información clave ("cuota 0/…").
- El botón flotante tapa el pie (Inicial) en algunas posiciones de la lista.

**Mejoras propuestas**
- Cifra principal: lo que tiene el fondo (inicial + aportes − retiros), con "Aportado" debajo.
- Historial: los últimos 3 aportes y "Ver los 14 aportes". Eliminar un aporte pasa a hacerse
  tocándolo, con confirmación, en vez de con una papelera fija en cada fila.
- Subtítulo: primero lo importante (cuota o próximo aporte) y luego la cuenta.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Fondos de inversión | Fondos |
| APORTADO EN TUS FONDOS | Tienes en fondos |
| 2 fondos abiertos · 2 con aporte periódico | 2 fondos · 2 con aporte automático |
| Abiertos | Tus fondos |
| Toca un fondo para ver sus aportes; mantén pulsado para editarlo. Usa + para crear un fondo o para aportar, retirar o cerrar. | (se quita) |
| $X · Inicial | $X (lo que tiene) · aportaste $Y |
| Ahorros · próximo 9 dic. | Próximo aporte 9 dic · Ahorros |
| Tarjeta de Crédito · cuota 0/12 | Cuota 0 de 12 · Tarjeta de crédito |
| Aporte · -$X | Aporte · $X (color neutro) |
| Sin aportes todavía | Aún no hay aportes |
| Al vencer ≈ | Al vencer tendrías ≈ |
| Vence el 12 dic. 2027 · 9,5 % E.A. | Vence el 12 dic 2027 · 9,5 % al año |
| Vas $X por debajo de lo esperado. | Te faltan $X para ir al día. |
| Venció el …: ciérralo con el monto que te pagaron. | Venció el …. Ciérralo con lo que te pagaron. |
| Sin fondos abiertos · Toca + para crear el primero; sus aportes se registran en Movimientos. | Aún no tienes fondos · Toca + Fondo para crear el primero. |
| ¿Cerrar "X"? · Se registrará el retiro final de $X y la inversión pasará a Cerradas con su rendimiento. Puedes reabrirla después deslizándola a la derecha. | ¿Cerrar "X"? · Anotamos el retiro final de $X y el fondo pasa a Cerrados. Podrás reabrirlo. |
| Eliminar aporte · Se eliminará este aporte del historial y de Movimientos. | ¿Eliminar este aporte? · También se quita de Movimientos. |
| ¿Cuánto podrías tener en unos años? · Proyecta un fondo con tus aportes, la rentabilidad esperada y sus comisiones, y compáralo con otro. · Simular un fondo | ¿Cuánto tendrías en unos años? · Prueba aportes, rentabilidad y comisiones antes de invertir. · Simular |

### 3.11 Hoja "+ Fondo" (Nuevo Fondo | Movimientos)

**Problemas detectados**
- El título "Nuevo fondo" y la pestaña "Nuevo Fondo" se duplican, con mayúsculas distintas.
- En Movimientos hay dos SegmentedControl idénticos apilados: no se sabe cuál manda.
- La X ("Cerrar") y la pastilla "Cerrar" se llaman igual, así que TalkBack anuncia dos "Cerrar".
- "Monto" no dice que es el monto inicial.
- Retirar no pregunta a qué cuenta llega el dinero.
- Cerrar muestra "Rendimiento (-100%) -$X" antes de escribir nada, y "Cerrar inversión" está
  activo con $0.
- La altura de la hoja salta al cambiar de pastilla.

**Mejoras propuestas**
- Un solo nivel de selección: `Nuevo · Aportar · Retirar · Cerrar`, en un SegmentedControl de 4.
  Si se quieren mantener dos niveles, el segundo debe verse distinto (chips pequeños).
- Título fijo "Fondo" o, mejor, un título por acción ("Nuevo fondo", "Aportar a un fondo"…), sin
  repetirlo en la pestaña.
- Rendimiento solo cuando ya hay un retiro final escrito.
- En Retirar y Cerrar, campo "¿A qué cuenta llega?".

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Nuevo Fondo · Movimientos | Nuevo · Aportar · Retirar · Cerrar |
| Mover dinero de un fondo | Aportar a un fondo / Retirar de un fondo / Cerrar un fondo |
| Nombre del fondo · Ej.: Fondo de emergencia | Nombre · Ej.: Fondo de emergencia |
| Monto | Con cuánto empiezas |
| Cuota mensual | Cuota al mes |
| Plazo fijo con cuota fija · Como un ahorro programado: una cuota al mes durante el plazo, con una tasa pactada. | Ahorro programado · Pagas una cuota fija cada mes durante un plazo, con una tasa acordada. |
| Aporte periódico · Sage registra el aporte solo cada vez que toque. | Aporte automático · Lo anotamos cada mes por ti. |
| Plazo / Tasa E.A. | Plazo (meses) / Tasa anual |
| Vence el …. Con N cuotas de $X recibirías ≈ $Y. | Al final (…) tendrías cerca de $Y con N cuotas de $X. |
| Monto del aporte · Confirmar aporte | Cuánto aportas · Aportar $X |
| Monto retirado · Confirmar retiro | Cuánto retiras · Retirar $X |
| Retiro final · Pon 0 si ya retiraste todo. | ¿Cuánto te entregaron al cerrar? · Escribe 0 si ya lo retiraste todo. |
| Rendimiento (-100%) -$X (sin escribir) | Se muestra solo con el monto escrito: "Ganaste $X (+N %)" o "Perdiste $X (−N %)" |
| Cerrar inversión | Cerrar fondo |
| X (Cerrar) en TalkBack | Cerrar hoja |

### 3.12 Simular fondo

**Problemas detectados**
- Es un formulario largo que empieza por "Nombre de la simulación", un dato que no hace falta para
  simular.
- No se ve nada hasta tocar "Simular".
- "Tres escenarios | Tasa fija" y "Tasa efectiva anual" son jerga.
- En los resultados aparecen "Eje horizontal: años. Línea punteada: …": son instrucciones de lectura
  del gráfico.

**Mejoras propuestas**
- Pedir el nombre al guardar, no al simular.
- Si el design system lo permite sin cambiar el baseline, mostrar el resultado en vivo arriba
  (una tarjeta "En 10 años tendrías ≈ $X"). Si no, mantener el botón.
- Leyendas del gráfico como chips con color en lugar de frases.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Simular fondo | Simular un fondo |
| Nombre de la simulación · Fondo A | (pasa a "Guardar simulación" → Nombre) |
| Aporte inicial / Aporte mensual / Plazo | Con cuánto empiezas / Cuánto pones al mes / Durante cuántos años |
| Rentabilidad esperada · Tres escenarios / Tasa fija | ¿Cuánto podría rendir? · Comparar 3 escenarios / Una sola tasa |
| Conservador / Moderado / Agresivo | Prudente / Medio / Arriesgado |
| Tasa efectiva anual, antes de comisiones. Es una estimación: ningún fondo garantiza su rentabilidad. | Rentabilidad al año, antes de comisiones. Es una estimación: ningún fondo la garantiza. |
| Comisiones · Administración (% anual, Sobre el saldo.) · Por aporte (Sobre cada aporte.) | Comisiones · Por manejo (al año, sobre tu saldo) · Por aporte (en cada aporte) |
| En N años tendrías · escenario moderado | En N años tendrías ≈ $X (escenario medio) |
| Lo que cuestan las comisiones · Sin comisiones tendrías $X. | Las comisiones te cuestan $Z · Sin ellas tendrías $X. |
| Eje horizontal: años. Línea punteada: lo que aportas, sin rendimientos. | Leyenda: ● Saldo  ┄ Lo que aportas |
| Escenario moderado (o tasa fija) de cada simulación. Son estimaciones, no rentabilidades garantizadas. | Usamos el escenario medio de cada simulación. Son estimaciones. |
| No hay otra simulación guardada · Guarda otra simulación, con otra rentabilidad o comisión, para compararlas. | Aún no tienes otra simulación · Guarda otra con distinta rentabilidad o comisión para compararlas. |

### 3.13 Calendario

**Problemas detectados**
- La pantalla está bien resuelta: leyenda, puntos de color y "hoy" resaltado.
- El aporte a un fondo aparece como "Alimentación · Gasto", sin el nombre del fondo (bug B5).
- El vacío manda a otra pantalla ("con el botón + de Movimientos") y aquí no hay botón +.
- "Neto del día" se muestra aunque el día tenga un solo movimiento.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Sin movimientos este día · Toca otro día del calendario o registra uno con el botón + de Movimientos. | Nada este día · Toca otro día o registra un movimiento. + botón "+ Movimiento" con la fecha ya puesta |
| Neto del día | Balance del día (solo con 2 o más movimientos) |
| Alimentación · Gasto | Mismo título que en Movimientos (nombre o nota) · categoría |

### 3.14 Tendencias

**Problemas detectados**
- Cuando todo el gasto del mes es recurrente, la tarjeta principal muestra "$0" con un gráfico vacío.
- La línea "COP por día, sin pagos recurrentes. Línea punteada: promedio." explica la gráfica con
  jerga.
- Se mezclan "pagos" y "movimientos" para la misma idea.
- El aporte a un fondo cuenta como gasto (bug B5).

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Tendencias de gasto | Tendencias |
| GASTO DIARIO PROMEDIO | Gastas al día (en promedio) |
| COP por día, sin pagos recurrentes. Línea punteada: promedio. | Sin contar suscripciones ni cuotas · ┄ promedio |
| $X menos que en noviembre | $X menos que en noviembre (sin cambio) |
| Recurrentes y puntuales | Fijos y del día a día |
| 100 % del gasto es recurrente y 0 % puntual | Todo tu gasto de este mes fue fijo |
| 100 % · 2 pagos / 0 % · 0 movimientos | 2 pagos · 100 % / 0 gastos · 0 % |
| En qué se va | En qué se te va |
| Aún no hay movimientos · Registra tus gastos para ver sus tendencias, o carga datos de ejemplo para explorar la app. | Aún no hay gastos · Registra algunos para ver tus tendencias, o prueba con datos de ejemplo. |

### 3.15 Reportes

**Problemas detectados**
- Las tarjetas son claras, pero las descripciones son largas y técnicas ("CSV", "PDF").
- "Diciembre 2026" va en mayúscula a mitad de frase.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Movimientos (CSV) · Los movimientos de Diciembre 2026. Se abre en Excel, Google Sheets y otras hojas de cálculo. | Tus movimientos en Excel · Los de diciembre de 2026, para abrir en Excel o Google Sheets. |
| Exportar CSV | Descargar para Excel |
| Resumen del período (PDF) · Balance, categorías, presupuestos e inversiones de Diciembre 2026, listo para imprimir o compartir. | Resumen en PDF · Saldo, categorías, presupuestos y fondos de diciembre de 2026, listo para compartir. |
| Exportar resumen PDF | Descargar PDF |
| Los archivos se guardan en la carpeta Descargas del dispositivo. Sage no los envía a ningún lado. | Se guardan en Descargas. No salen de tu celular. |

### 3.16 Categorías

**Problemas detectados**
- El formulario "Nueva categoría" siempre visible arriba empuja la lista. Es una acción poco
  frecuente.
- "Fija" no explica nada.
- El aviso de borrado es muy fuerte ("y todo lo que la use…") pero está bien que lo sea.

**Mejoras propuestas**
- Pasar "Nueva categoría" a un botón flotante "+ Categoría", con hoja, como el resto de pantallas.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Gastos · 5 / Ingresos · 3 | (sin cambio) |
| Nueva categoría de gasto · Ej.: Regalos | + Categoría (hoja) · Ej.: Mascotas |
| Tus categorías | Tus categorías (sin cambio) |
| Del sistema · Fija | De la app · (sin chip; candado pequeño) |
| Sage las usa para transferencias, ajustes, cobros automáticos y aportes a fondos. No se pueden renombrar ni eliminar. | La app las usa para transferencias, cobros automáticos y aportes. No se pueden cambiar. |
| Sin categorías de gasto · Créala arriba para poder clasificar tus movimientos. | Aún no tienes categorías de gasto · Crea una para ordenar tus movimientos. |
| Ese nombre lo usa Sage para una categoría del sistema. | Ese nombre ya lo usa la app. Prueba otro. |
| ¿Eliminar "X"? · Se elimina la categoría junto con sus subcategorías y todo lo que la use: movimientos, presupuestos, suscripciones, inversiones y planes de cuotas. Esta acción no se puede deshacer. | ¿Eliminar "X"? · Se borran también sus subcategorías y todo lo que la usa: movimientos, presupuestos, suscripciones, fondos y cuotas. No podrás recuperarlo. |

### 3.17 Apariencia

**Problemas detectados**
- 21 colores de acento son demasiados: varios casi no se distinguen (Rosa / Rosa Polvo, Burdeos /
  Vinotinto, Azul Acero / Azul Pizarra).
- "Botones, selección y barras de progreso. Ahora: Azul Marino." es una explicación técnica.

**Mejoras propuestas**
- Reducir a 8 a 10 acentos bien distintos (decisión tuya, sección 4).

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Automático sigue el modo claro u oscuro del teléfono. | Automático usa el mismo tema que tu celular. |
| Color de acento · Botones, selección y barras de progreso. Ahora: Azul Marino. | Color principal · Azul Marino |
| Reducir animaciones · Sustituye las animaciones por cambios instantáneos. | Menos animaciones · Los cambios de pantalla son instantáneos. |

### 3.18 Moneda

**Problemas detectados**
- Los nombres de las monedas están en inglés ("Colombian Peso", "US Dollar").
- "Re-etiqueta tus montos sin convertirlos" es una frase técnica, y es la advertencia más importante
  de la pantalla.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Moneda de la app | Tu moneda |
| COP · Colombian Peso / USD · US Dollar | Peso colombiano · COP / Dólar estadounidense · USD |
| Símbolo $ · sin decimales | $ · sin decimales (sin cambio) |
| Buscar entre todas las monedas | Buscar otra moneda |
| Sage usa una sola moneda. Cambiarla re-etiqueta tus montos sin convertirlos. | La app usa una sola moneda. Si la cambias, tus montos no se convierten: solo cambia el símbolo. (como aviso visible) |
| Símbolo · Dónde va el símbolo en los montos de toda la app. | Dónde va el símbolo |

### 3.19 Notificaciones

**Problemas detectados**
- La pantalla está bien. Los textos se pueden acortar.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Avisos | Recordatorios |
| Corte y pago de tarjetas · Recuérdame el día de corte y de pago de mis tarjetas de crédito. | Corte y pago de tarjetas · Te avisamos el día de corte y el de pago. |
| Presupuesto alcanzado · Avísame cuando un gasto alcance el límite de una categoría. | Límite de presupuesto · Te avisamos cuando llegues al límite de una categoría. |
| Recordar antes del cobro · El aviso llega 2 días antes de cada cobro. | Avisarme antes del cobro · 2 días antes |
| Si el teléfono tiene las notificaciones de Sage apagadas, actívalas en los ajustes del sistema. | ¿No te llegan? Revisa que las notificaciones de Sage estén activas en tu celular. + botón "Abrir ajustes" |

### 3.20 Seguridad y bloqueo

**Problemas detectados**
- El texto de biometría tiene 4 líneas y una nota de escritorio que no aplica en el celular.
- El estado del PIN se repite en el subtítulo y en el interruptor.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Bloqueo con PIN · Pedir PIN al abrir Sage | Pedir PIN al abrir Sage |
| Desactivado. La app abre sin pedir PIN. / Activo. Te pediremos el PIN al abrir la app. | (se quita; el interruptor ya lo dice) / Define tu PIN abajo para activarlo. (sin cambio) |
| Ver el bloqueo | Ver cómo se ve |
| Biometría · Huella o rostro · Con el bloqueo con PIN activo, si el teléfono tiene huella o rostro configurados podrás desbloquear con ellos. El PIN sigue sirviendo de respaldo. (No disponible en la versión de escritorio.) | Huella o rostro · Entra con tu huella o tu rostro. Si fallan, usa el PIN. (Nota de escritorio solo en escritorio.) |
| De 4 a 8 dígitos. Lo necesitarás para abrir la app. | Entre 4 y 8 números. |
| Los PIN no coinciden. | Los PIN no son iguales. |
| ¿Desactivar el bloqueo con PIN? · Cualquiera con acceso a este dispositivo podrá abrir la app y ver tus finanzas. | ¿Quitar el PIN? · Cualquiera con tu celular podrá ver tus finanzas. |
| (Bloqueo) Escribe tu PIN para entrar · Tus datos viven solo en este teléfono. | Escribe tu PIN · (sin la segunda línea en cada apertura) |
| Verificando… | (sin cambio) |

### 3.21 Copia de seguridad

**Problemas detectados**
- "Cifrar" es jerga.
- "Se guarda en Descargas con extensión .finzbkp." le habla al usuario de una extensión de archivo.
- Lo más peligroso (restaurar reemplaza todo) está bien señalado.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Exportar / Importar | Guardar una copia / Recuperar una copia |
| Cifrar con contraseña · Sin la contraseña nadie podrá abrir la copia, ni tú: guárdala en un lugar seguro. | Proteger con contraseña · Sin ella nadie podrá abrir la copia, ni siquiera tú. Guárdala bien. |
| Mínimo 8 caracteres. | Al menos 8 caracteres. |
| Repetir contraseña | Escríbela otra vez |
| Crear copia | Guardar copia |
| Se guarda en Descargas con extensión .finzbkp. | Se guarda en Descargas. |
| Restaurar reemplaza todos tus datos actuales por los del archivo. Si quieres conservarlos, crea una copia antes. | Recuperar una copia borra lo que tienes ahora y pone lo del archivo. Guarda una copia antes si quieres conservarlo. |
| Contraseña (si la tiene) | Contraseña de la copia (si tiene) |
| Elegir archivo y restaurar | Elegir copia |

### 3.22 Acerca de y Sugerencias

**Problemas detectados**
- Están bien.
- En Sugerencias se repite que la app la hace una persona, y la tarjeta "Desarrollador" muestra el
  correo completo como texto, cuando el botón ya abre el correo.

**Versión mejorada de los textos**

| Hoy | Propuesto |
|---|---|
| Si sabes a dónde va, sabes lo que tienes. | (sin cambio: buen eslogan) |
| Tus datos viven solo en este dispositivo. No hay servidores, cuentas ni telemetría. | Tus datos se quedan en tu celular. Sin servidores, sin cuentas, sin rastreo. |
| Sage pide huella o rostro para desbloquear la app y notificaciones para tus recordatorios. Nada más: no hay acceso a contactos, ubicación ni internet. | Sage solo pide huella o rostro (para desbloquear) y notificaciones (para recordatorios). No usa tus contactos, tu ubicación ni internet. |
| ¿Algo que mejorar? · Sage la hace una sola persona. Cada idea, duda o error que reportes se lee. | ¿Algo que mejorar? · Sage la hace una sola persona y lee cada mensaje. |
| Desarrollador · Hecha por … Escribe a (correo). | Hecha por … (el correo queda en el botón) |
| Para que sea útil | Para ayudarte mejor, cuéntame: |
| Escribir un correo · Se abre tu app de correo con el asunto ya escrito. | Escribir un correo |

### 3.23 Selector de opciones (hojas de Categoría, Cuenta, etc.)

**Problemas detectados**
- Las categorías se muestran con su inicial ("A", "O", "S") en lugar de su ícono y color. En el
  resto de la app ya existen íconos por categoría (`CategoryIcons.kt`).
- TalkBack dice "Drag handle" en inglés.

**Mejora:** usar el mismo ícono y color de categoría que en Movimientos.

---

## 4. Decisiones

**Respuestas (2026-12-07):** 2 sí · 3 sí · 4 sí · 5 **impersonal** (nada de "te avisamos"; "Se avisa…", "Se anota automáticamente") · 6 **términos de banco** (Conservador / Moderado / Agresivo, E.A.). **1: cierre del mes visible.** Aportes y retiros (filas con `investmentId`) dejan de ser gastos o ingresos y se muestran como dinero que va a tus fondos o vuelve de ellos:
- Resumen, tarjeta "Cómo cerró el mes": Ingresos − Gastos − A tus fondos + De tus fondos = Cambio en tus cuentas. El total cuadra con la variación del saldo de todas las cuentas, tarjetas incluidas.
- Saldo: En cuentas · En fondos (inicial + aportes − retiros) · Tarjetas → Patrimonio.
- Un aporte pagado con tarjeta de crédito sube la deuda, pero no es gasto.
- Los aportes no consumen presupuestos, y la meta de ahorro los cuenta como ahorro.
- En Movimientos y en Calendario: "Aporte · <fondo>", en color neutro.
- Sin migración: se deriva de `investmentId`.

Con la 5 y la 6, los textos propuestos en "nosotros" ("Te avisamos", "Lo anotamos", "Pasamos $X") se pasan a forma impersonal al aplicarlos, y en Simular fondo se conservan Conservador / Moderado / Agresivo y "E.A.".

### Preguntas originales

1. **¿Los aportes a fondos dejan de contar como gasto** en Tendencias y en "Gastos" del Resumen? Mi
   recomendación es que sí: el dinero sigue siendo tuyo y solo cambia de lugar.
2. **¿Reducimos los acentos de 21 a unos 8–10** bien distintos? Recomiendo que sí. A quien tenga
   puesto uno que se quite, se le pasa al más parecido.
3. **¿El modo "ocultar montos" aplica a toda la app?** Recomiendo que sí, con el mismo ojo en
   Resumen y en Cuentas.
4. **Hoja de + Fondo:** ¿un solo selector de 4 (Nuevo · Aportar · Retirar · Cerrar)? Recomiendo
   que sí.
5. **Tono:** este documento usa un "nosotros" puntual ("Te avisamos", "Lo anotamos"). ¿Prefieres
   eso o todo impersonal ("Se anota automáticamente")?
6. **Términos de inversión:** propongo "Prudente / Medio / Arriesgado" y "Tasa anual" en vez de
   "Conservador / Moderado / Agresivo" y "E.A.". ¿De acuerdo, o prefieres los términos que usan los
   bancos colombianos?
