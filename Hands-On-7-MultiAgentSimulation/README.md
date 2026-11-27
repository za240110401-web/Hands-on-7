# Hands-On 7 — Sistema Multiagente de Simulación en JADE

Este proyecto es un Sistema Multiagente (SMA) de **3 agentes** en JADE 4.6.0. Los agentes se comunican **directamente, punto a punto**, con `ACLMessage` (REQUEST / INFORM / FAILURE). Ninguno se registra ni busca a otros en el *Directory Facilitator*: cada agente conoce al destinatario por su nombre local, `new AID("Predictivo", AID.ISLOCALNAME)`.

```
            REQUEST (datos clave=valor)             ┌──────────────────────────────┐
         ┌────────────────────────────────────────► │ Predictivo  (SLR / MLR / PR) │
┌────────┴───────┐ ◄──────── INFORM / FAILURE ───── └──────────────────────────────┘
│    Decisor     │
│  (Interfaz)    │          REQUEST                 ┌──────────────────────────────┐
└────────┬───────┘ ───────────────────────────────► │ Estocastico (Transf. Inversa)│
         └──────────────── INFORM / FAILURE ─────── └──────────────────────────────┘
```

| Agente (nombre JADE) | Clase | Responsabilidad |
|---|---|---|
| `Decisor` | `sma.DecisorAgent` | Toma los datos de la clase `DataSets` (hardcode). Infiere **sin calcular** qué especialista los atiende, le envía un REQUEST y muestra la respuesta. |
| `Predictivo` | `sma.PredictiveAgent` | Ajusta SLR, MLR o PR. Devuelve la ecuación, R² y **5 predicciones**. |
| `Estocastico` | `sma.StochasticAgent` | Montecarlo por **Transformada Inversa**. Devuelve **P_falla en %** (riesgo de SLA). |

## Regla de inferencia del Decisor

El Decisor solo revisa **qué claves existen**. No hace ningún cálculo.

- Si hay vectores `X` (o `X1`, `X2`, …) **y** `Y` → **Agente Predictivo**.
- Si hay ensayos `N` **sin** serie `Y` → **Agente Estocástico**.
- Si no se cumple ninguna de las dos, muestra un mensaje de error y no envía nada.

Una vez en el Agente Predictivo, el modelo se elige así:

| Claves | Modelo |
|---|---|
| `X`, `Y` | Regresión Lineal Simple (SLR) |
| `X`, `Y`, `grado` | Regresión Polinomial (PR) del grado indicado |
| `X1`, `X2`, …, `Y` | Regresión Lineal Múltiple (MLR) |

Las 5 predicciones **continúan la serie de cada X** con su paso promedio. Por ejemplo, con `X=1,2,3,4,5` se predice en x = 6, 7, 8, 9, 10.

Si en MLR un predictor es combinación lineal de los otros, se excluye del ajuste y el reporte lo avisa. Es el caso del ejemplo de clase, donde `X2=10,20,30` es igual a 10·`X1`: con colinealidad perfecta, X'X es singular y no tiene solución única.

## Transformada Inversa (escenario de clase: riesgo SLA del microservicio)

1. Se genera `U ~ U[0, 1)`.
2. Se calcula `X = a + (b − a)·U`, el tiempo de atención simulado.
3. Se aplica `P_falla = (#peticiones con X > T_max / N) × 100 %`.

El agente también imprime:
- las primeras 5 peticiones simuladas;
- el tiempo promedio;
- la **prueba χ² de uniformidad** de la presentación (k = 4 tramos, ν = 3, α = 0.05, χ²tabla = 7.815);
- la probabilidad teórica `(b − T_max)/(b − a)` para comparar.

Con `N=200, a=2, b=8, T_max=6` el valor teórico es 33.33 %. La simulación da un número cercano que cambia en cada corrida. Para repetir exactamente la misma corrida, agrega `semilla=7` (con esa semilla sale P_falla = 33.50 % y χ²calc = 2.08).

Se implementó solo la Transformada Inversa porque la práctica pide implementar uno de los dos métodos. Si llegan datos de Hit-or-Miss (`P_max`), el agente responde FAILURE con una explicación.

## Datos de entrada (hardcode)

Los datos están escritos directamente en el código, en su propia clase [DataSets.java](src/main/java/data/DataSets.java), separada del agente. El Decisor los obtiene con `DataSets.all()`. Cada cadena es un conjunto de datos en formato `clave=valor` separado por `;`. Solo contiene los datos del fenómeno: el método no se indica, porque lo infiere el Decisor.

```java
private static final String[] DATASETS = {
    "X=1,2,3,4,5; Y=2.1,3.9,6.2,8.0,10.1",                      // -> SLR
    "X1=1,2,3,4,5,6; X2=3,1,4,1,5,9; Y=8,9,14,13,19,28",        // -> MLR
    "X=1,2,3,4,5,6; Y=2.2,5.1,10.3,17.2,26.1,37.0; grado=2",    // -> PR
    "N=200; a=2.0; b=8.0; T_max=6.0",                           // -> Transformada Inversa
};
```

El Decisor procesa los casos en orden. Para cada uno envía el REQUEST, espera la respuesta, la imprime y pasa al siguiente. Al terminar el último caso, cierra la plataforma JADE. Para probar otros datos, edita o agrega cadenas en el arreglo de `DataSets` y vuelve a compilar. No hace falta tocar el agente.

## Compilar y ejecutar en Linux

Desde la carpeta `MultiAgentSimulation` (las rutas son relativas a ella):

```bash
JADE_JAR="../JADE-all-4.6.0/JADE-bin-4.6.0/jade/lib/jade.jar"
mkdir -p out
javac --release 25 -encoding UTF-8 -cp "$JADE_JAR" -d out $(find src/main/java -name '*.java')
java -cp "out:$JADE_JAR" sma.Launcher
```

En VS Code (con `MultiAgentSimulation` abierta como carpeta): `Ctrl+Shift+P` → **Tasks: Run Task** → **Hands-On 7: compilar y ejecutar SMA**.

## Estructura

```
src/main/java/
  sma/        Launcher, DecisorAgent, SpecialistAgent (base REQUEST→INFORM),
              PredictiveAgent, StochasticAgent
  regression/ RegressionAnalyzer (elige el modelo y arma el reporte) y los modelos
              reutilizados del proyecto AgentBasedSimulation: LeastSquaresRegression,
              SRL, MLR, PolynomialRegression, RegressionOutput
  stochastic/ InverseTransformSimulator
  common/     DataParser (lectura de clave=valor)
  data/       DataSets (conjuntos de datos de entrada, hardcode)
```
