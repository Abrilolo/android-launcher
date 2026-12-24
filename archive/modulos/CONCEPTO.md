# Idea conceptual de cada apartado

Archivado el 2026-12-22. Estos apartados vivían dentro del launcher y ya no se compilan ni se instalan. Aquí está la idea de cada uno, no cómo estaba programado.

**La idea de fondo:** el launcher iba a ser una sola app que acompaña el día. Muestra lo que toca ahora, registra con el menor esfuerzo posible, y los apartados se avisan entre sí: un gasto en comida pide la comida, y pasarse de kcal sugiere un ejercicio.

| Apartado | En una frase |
| --- | --- |
| [Finanzas](#finanzas) | Cuánto puedo gastar hoy sin afectar el mes |
| [Banco](#banco-dentro-de-finanzas) | Dónde está mi dinero y qué debo |
| [Dieta / Comida](#dieta--comida) | Qué me falta comer y beber hoy |
| [Ejercicio](#ejercicio) | Qué entreno hoy, y registrarlo serie por serie |
| [Notas](#notas) | Pendientes rápidos por aspecto de mi vida |
| [Rutinas](#rutinas) | El día dividido en fases que empiezan solas |
| [Recordatorios](#recordatorios) | Avisos que solo suenan en su fase |
| [Registro obligatorio](#registro-obligatorio) | No dejar pasar un pago sin anotarlo |
| [Bancos](#bancos-bóveda-de-apps) | Las apps del banco, detrás de la huella |
| [Asistentes IA](#asistentes-ia) | Claude, ChatGPT y Gemini a un toque |
| [Semana](#semana) | Cómo va la semana en todo, de un vistazo |
| [Conexión PC · Nook](#conexión-pc--nook) | Mandar cosas de la PC al teléfono |
| [Respaldo](#respaldo) | Todos mis registros en un archivo mío |

## Finanzas

**Pregunta que responde:** ¿cuánto dinero tengo disponible de verdad?

- Todo ingreso se clasifica primero: ¿es para mi estabilidad económica? Si lo es, alimenta el presupuesto. Si no, es una transferencia, un regalo o un servicio, y queda aparte.
- El presupuesto se reparte en orden: gastos fijos, ahorro (un porcentaje que yo elijo) y lo que queda es la **bolsa de gastos extras**.
- El día afecta a la semana y la semana al mes: si hoy gasto de más, baja lo que puedo gastar los días siguientes.
- Se distingue lo **planeado** (pagos con fecha) de lo **real** (lo que ya se gastó).
- Topes editables por tema, como comida o transporte. Una comida fuera de presupuesto cuenta como gasto extra.
- Cuentas compartidas: pago yo y queda anotado lo que me deben los demás.
- Meta de ahorro con una alcancía que se llena y dice si voy a tiempo.

**Vistas:** Hoy, Resumen, Banco y Presupuesto. **Widgets:** Disponible, Semana y mes, Presupuesto, Pagos, Meta, Bolsa y Por cobrar.

### Banco (dentro de Finanzas)

- Cuentas, efectivo y tarjetas en un solo lugar, con dos cifras: "Mi dinero" y "Libre" después de deudas y gastos fijos.
- Las tarjetas entienden su fecha de corte y de pago: una compra cae en el pago que le corresponde.
- Mover dinero entre mis cuentas o pagar una tarjeta no cuenta como gasto.

## Dieta / Comida

**Pregunta que responde:** ¿cuánto me queda por comer hoy?

- Lo principal es lo que queda: kcal en grande, luego proteína y fibra contra la meta.
- Las comidas del día tienen hora y estado. Se marcan con un toque o se registran desde una receta o por ingredientes.
- Recetas propias con foto, pasos y porciones. Los ingredientes traen sus valores nutricionales y también puedo crear los míos.
- Agua como vasos o termos que se llenan al tocarlos, repartidos a lo largo del día.
- Hábitos diarios sencillos: caminar después de comer, sin azúcar, proteína, dormir.
- La semana muestra kcal, proteína, fibra, peso e IMC.

**Conexiones:** si paso la meta de kcal, Ejercicio propone uno que lo compense. Un gasto en comida puede pedir registrar la comida.
**Widgets:** Hoy, Comidas y Agua.

## Ejercicio

**Pregunta que responde:** ¿qué me toca hoy?

- Hoy abre con la rutina del día, su hora y los músculos que trabaja, sobre un mapa del cuerpo.
- La sesión va un movimiento a la vez: peso, repeticiones, "serie hecha" y un anillo de descanso.
- El plan cubre esta semana y las siguientes. Un cambio puede ser solo para ese día o para todas las semanas.
- Biblioteca de movimientos por grupo muscular, que puedo ampliar.
- La meta es la constancia (semanas seguidas cumplidas). El peso y las medidas son solo un registro.

**Widgets:** Hoy, Constancia y Semana.

Hubo una versión anterior con un muñequito animado; está en `archive/exercise-scene/`.

## Notas

**Pregunta que responde:** ¿qué tengo pendiente y de qué aspecto?

- Notas cortas por aspecto: Trabajo, Escuela, Ejercicio, Comida, Dieta, Finanzas, Ideas y General.
- Cada nota es un pendiente hasta marcarla. Los pendientes se ven como puntos sobre el ícono de su aspecto, sin contadores.
- Resalta el aspecto que va con el momento del día, por ejemplo Trabajo en horas de trabajo.
- Una nota se puede fijar para verla en el inicio.

**Widget:** Nota fijada.

## Rutinas

**Pregunta que responde:** ¿en qué parte del día estoy y qué sigue?

- El día se divide en **fases** editables. Las iniciales eran Inicio, Traslado, Trabajo, Salida y Casa.
- Una fase empieza por hora, o al llegar o salir de un lugar (casa, oficina, gimnasio).
- Cada fase tiene acciones: agua, caminar, música, podcast, descanso, ordenar, gimnasio, dormir o avisar por WhatsApp que ya salí.
- Hay dos formas de usarlas: elegir libremente cuáles, o en cadena, una tras otra, como al llegar a casa.
- La fase también decidía qué apps se abren sin pausa.

**Widget:** Rutinas, que cambiaba solo y ponía primero lo más urgente (un pago, una comida cercana, el entrenamiento o el siguiente paso).

## Recordatorios

- Cada recordatorio pertenece a una fase y solo suena durante ella. Si ya está hecho, no suena.
- Se ven como campanas con su hora, sin texto; el título solo aparece al editar.
- Las alarmas seguían siendo del Reloj del teléfono. El launcher solo mostraba la siguiente.

## Registro obligatorio

**Idea:** que registrar un gasto no dependa de acordarme.

- El launcher leía solo los avisos de mis apps de banco y detectaba compras, ingresos, retiros y pagos de tarjeta.
- Al detectar un pago, el teléfono regresaba al launcher hasta guardarlo: ¿fue comida? → gasto → qué comí.
- Si era un ingreso, preguntaba de qué tipo.
- Al salir de la oficina pedía también las comidas sin marcar.
- Nunca bloqueaba llamadas, emergencias ni Ajustes.

## Bancos (bóveda de apps)

> Este apartado volvió al launcher el 2026-12-22.

- Las apps financieras no aparecían en la lista general: estaban juntas detrás de la huella o el PIN.
- Se cerraba sola a los pocos segundos, al abrir una app o al salir del launcher.
- El widget era solo un candado; nunca decía qué había dentro.

## Asistentes IA

- Claude, ChatGPT y Gemini como íconos de puntos, cada uno con su propia animación.
- Un widget podía mostrar los tres o uno solo con atajos: foto para el chat, imagen de la galería, voz o código.
- Respetaban los horarios: fuera de su hora pasaban por la pausa.

## Semana

- La página a la izquierda del inicio: un resumen de solo lectura, de lunes a domingo, con tarjetas de Ejercicio, Finanzas, Dieta y Cuerpo.
- Tocar una tarjeta abría ese apartado.

## Conexión PC · Nook

- El teléfono y la PC se encuentran solos cuando están en la misma red Wi-Fi.
- Desde la PC se mandaban registros y mensajes rápidos al launcher, y se podía responder desde el teléfono.
- Un punto en el inicio indicaba si la PC estaba conectada.

## Respaldo

- Todos los registros en un archivo que yo guardo donde quiera (Drive, Descargas).
- Importar nunca borra: solo agrega lo que falta, así que repetirlo no duplica nada.
- El mismo archivo iba a alimentar una vista web.

## Lenguaje visual que compartían

- Fondo negro, íconos de trazo o de puntos y muy poco texto. Los widgets casi no llevaban palabras.
- El avance se muestra con puntos, barras o anillos, nunca con contadores tipo "6/6".
- El color significa algo: el estado del dinero, lo hecho, lo que sigue o lo que se pasó.
- Una vista responde primero su pregunta principal; el detalle se abre al tocar.

---

**Sobre esta carpeta:** guarda el código tal como estaba, con las mismas rutas del proyecto, incluidas las versiones originales de los archivos del launcher que se recortaron. Para recuperar un apartado, se toma de aquí y se vuelve a conectar al launcher.
