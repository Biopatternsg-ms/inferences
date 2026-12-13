# Feature Specification: Reorganización del Pipeline de Inferencias y Desacoplamiento de la Base de Conocimiento

**Feature Branch**: `009-reorganize-inference-pipeline`

**Created**: 2026-12-13

**Status**: Draft

**Input**: User description: "basado en /home/yacson/Proyectos/biopatternsg-ms/SDD/inferences/Reorganizar_pipeline"

## Clarifications

### Session 2026-12-13

- Q: Al retirar el nivel de restricción de la configuración de inferencia, ¿cómo debe obtener y filtrar el sistema los eventos biológicos de la base de conocimiento al ejecutar la inferencia de pathways? → A: Consumir todos los eventos de la base de conocimiento del pipeline, filtrando únicamente si la solicitud de ejecución especifica una lista explícita de objetos restringidos.
- Q: Al eliminar el mapa de roles de la configuración de inferencia, ¿de dónde deben obtenerse los roles biológicos de los objetos al consultar pathways, pathways agrupados y grafos de pathways? → A: Leer en modo solo-lectura los roles activos (`confirmedRoles` con respaldo en `meshRoles`) desde los objetos biológicos de la base de conocimiento curada.
- Q: ¿Qué debe devolver exactamente la consulta de objetos de cierre de un pipeline al leer los roles confirmados de la base de conocimiento manteniendo el contrato actual? → A: Devolver la lista de objetos de cierre guardados en la configuración de inferencia, filtrando únicamente aquellos que sigan presentes en la base de conocimiento curada con roles activos válidos (`confirmedRoles`, con respaldo en `meshRoles`).
- Q: Cuando se solicita guardar una configuración de inferencia con una profundidad máxima fuera del rango permitido (menor a 1 o mayor a 20), ¿cómo debe responder el sistema? → A: Rechazar la solicitud con un error de validación cuando el valor esté fuera de 1–20, y aplicar el valor por defecto `10` únicamente cuando el campo se omita o sea nulo.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Configurar y consultar parámetros exclusivos de inferencia (Priority: P1)

Como usuario investigador que diseña un pipeline de análisis biológico, quiero guardar y consultar únicamente los parámetros de inferencia de pathways (resumen de la base de conocimiento, profundidad máxima y reglas de roles para eventos de inicio, intermedios y fin), sin tener que proporcionar ni recibir atributos de curación de la base de conocimiento como el nivel de restricción o listados de roles globales, para que la configuración de inferencias esté claramente separada de la construcción de la base de conocimiento.

**Why this priority**: Es el núcleo funcional del servicio de inferencias tras la separación de responsabilidades (ADR-001). Permite desacoplar el flujo de configuración de inferencias del proceso de descubrimiento de roles en la base de conocimiento.

**Independent Test**: Se puede probar de forma independiente creando o actualizando una configuración de inferencia para un pipeline sin nivel de restricción ni roles globales, consultándola posteriormente por identificador de pipeline y verificando que se guarden los valores por defecto esperados, no se dispare descubrimiento de roles y se notifique la finalización del paso de configuración de inferencias con métricas exclusivamente de inferencia.

**Acceptance Scenarios**:

1. **Given** un pipeline válido y un usuario autenticado, **When** se registra una configuración de inferencia con los parámetros de resumen, profundidad máxima y reglas de roles de inicio, intermedios y fin (sin nivel de restricción ni roles de la base de conocimiento), **Then** el sistema persiste únicamente los parámetros de inferencia y devuelve la configuración almacenada sin campos de nivel de restricción ni roles globales.
2. **Given** una solicitud de configuración de inferencia donde se omiten parámetros opcionales, **When** el sistema procesa la configuración, **Then** aplica los valores por defecto: resumen de base de conocimiento activado, profundidad máxima igual a 10 (dentro del rango permitido de 1 a 20), primer rol de inicio igual a `LIGAND` y los demás listados de roles de eventos iguales a `PROTEIN`.
3. **Given** una configuración de inferencia guardada correctamente, **When** el sistema notifica el avance del pipeline al servicio de control de pipelines, **Then** marca el paso de configuración de inferencias como completado enviando únicamente métricas de inferencia (resumen de base de conocimiento, profundidad máxima y las seis reglas de roles de eventos), sin incluir nivel de restricción y sin iniciar el paso de descubrimiento de roles.
4. **Given** un pipeline con configuración de inferencia registrada, **When** se consulta dicha configuración por identificador de pipeline, **Then** el sistema devuelve exclusivamente los parámetros de inferencia y los objetos de cierre asociados, sin nivel de restricción ni roles globales; si el pipeline no tiene configuración, informa que no fue encontrada.

---

### User Story 2 - Ejecutar razonamiento de pathways y selección de objetos de cierre usando roles confirmados (Priority: P1)

Como usuario investigador, quiero que tanto la consulta de candidatos a objetos de cierre como la ejecución del motor de inferencia de pathways utilicen en modo solo-lectura los roles biológicos confirmados de la base de conocimiento curada (con respaldo en los roles automáticos cuando no haya roles confirmados), para que los pathways inferidos reflejen fielmente la curación realizada previamente sobre la base de conocimiento.

**Why this priority**: Garantiza la continuidad e integridad del razonamiento biológico al consumir el nuevo modelo de base de conocimiento curada con roles confirmados y roles automáticos.

**Independent Test**: Se puede probar de forma independiente disponiendo de objetos biológicos con roles confirmados y roles automáticos en la base de conocimiento, ejecutando la consulta de objetos de cierre y la inferencia de pathways, y verificando que el razonamiento evalúe los roles confirmados (y recurra a los roles automáticos cuando los confirmados estén vacíos) sin modificar la base de conocimiento.

**Acceptance Scenarios**:

1. **Given** objetos biológicos en la base de conocimiento que poseen tanto roles automáticos como roles confirmados, **When** se consultan los candidatos a objetos de cierre o se ejecuta la inferencia de pathways para el pipeline, **Then** el sistema utiliza exclusivamente los roles confirmados como fuente de verdad de los roles activos de cada objeto biológico.
2. **Given** un objeto biológico en la base de conocimiento cuyos roles confirmados están vacíos o ausentes pero posee roles automáticos, **When** se consultan los objetos de cierre o se ejecuta la inferencia de pathways, **Then** el sistema utiliza los roles automáticos como respaldo para dicho objeto biológico.
3. **Given** un pipeline con pathways, grupos y grafos ya generados, **When** se solicita la eliminación de los pathways del pipeline, **Then** el sistema elimina únicamente los pathways, grupos y grafos generados, manteniendo intactos la base de conocimiento y los roles de los objetos biológicos.

---

### User Story 3 - Retirar capacidades de curación de base de conocimiento y dependencia con ontologías (Priority: P2)

Como equipo de ingeniería y operación de la plataforma, quiero que el servicio de inferencias deje de exponer las operaciones de descubrimiento, consulta, actualización y reinicio de roles de objetos biológicos (migradas al servicio de integración bibliográfica y base de conocimiento) y elimine toda dependencia con el servicio de ontologías, para reducir el acoplamiento entre servicios y evitar responsabilidades duplicadas.

**Why this priority**: Consolida el límite de responsabilidades definido en el ADR-001, elimina acoplamiento innecesario con el servicio de ontologías y reduce la superficie de mantenimiento y fallo del servicio de inferencias.

**Independent Test**: Se puede verificar de forma independiente comprobando que el servicio compila, inicia y opera completamente sin configuración ni conectividad hacia el servicio de ontologías, que las cuatro operaciones de gestión de roles de objetos biológicos ya no están disponibles en el servicio de inferencias y que las operaciones vigentes de objetos de cierre y pathways conservan su comportamiento habitual.

**Acceptance Scenarios**:

1. **Given** el servicio de inferencias desplegado sin configuración ni acceso al servicio de ontologías, **When** se inicia el servicio y se ejecutan flujos de configuración de inferencia, objetos de cierre y pathways, **Then** todas las operaciones funcionan normalmente sin errores ni referencias al servicio de ontologías.
2. **Given** las cuatro operaciones de descubrimiento, consulta, edición y reinicio de roles de objetos biológicos migradas al servicio propietario de la base de conocimiento, **When** un cliente intenta invocarlas en el servicio de inferencias, **Then** dichas operaciones ya no existen en el servicio de inferencias.
3. **Given** un pipeline con inferencias configuradas y base de conocimiento curada, **When** se invocan las operaciones vigentes de consulta y guardado de objetos de cierre, ejecución, eliminación, consulta, agrupación, marcado de favoritos y grafos de pathways, **Then** todas mantienen sus contratos y comportamientos esperados sin regresiones.

---

### Edge Cases

- **Objeto biológico sin roles confirmados ni automáticos**: Cuando un objeto biológico carece tanto de roles confirmados como de roles automáticos, se evalúa con una lista vacía de roles activos sin provocar errores durante la selección de objetos de cierre ni durante la inferencia de pathways.
- **Profundidad máxima fuera de rango**: Cuando se proporciona una profundidad máxima menor a 1 o mayor a 20, el sistema rechaza la solicitud con un error de validación; el valor por defecto `10` se aplica únicamente cuando la profundidad máxima se omite o es nula.
- **Consulta de configuración inexistente**: Cuando se solicita la configuración de inferencia de un pipeline que aún no tiene configuración registrada, el sistema responde indicando que el recurso no fue encontrado.
- **Limpieza de pathways sobre un pipeline sin resultados previos**: Cuando se solicita eliminar pathways de un pipeline que no tiene pathways, grupos ni grafos generados, la operación finaliza sin errores y sin alterar la base de conocimiento.
- **Ausencia de datos heredados**: No se requiere compatibilidad ni migración de configuraciones antiguas con nivel de restricción o roles globales, dado que no existen datos productivos almacenados.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: El sistema DEBE permitir crear y actualizar la configuración de inferencia de un pipeline aceptando exclusivamente parámetros de inferencia: identificador de pipeline, indicador de resumen de base de conocimiento, profundidad máxima, reglas de roles de eventos (inicio primero/segundo, intermedio primero/segundo, fin primero/segundo) y, opcionalmente, objetos de cierre.
- **FR-002**: El sistema DEBE excluir el nivel de restricción y los roles globales de la entrada, almacenamiento y respuestas de consulta de la configuración de inferencia, sin persistir ni devolver dichos atributos.
- **FR-003**: El sistema DEBE aplicar valores por defecto cuando se omitan parámetros opcionales en la configuración de inferencia: resumen de base de conocimiento activado (`true`), profundidad máxima `10` (solo cuando se omite o es nula; cualquier valor explícito menor a `1` o mayor a `20` DEBE ser rechazado con un error de validación), primer rol de inicio `["LIGAND"]` y el resto de reglas de roles `["PROTEIN"]`.
- **FR-004**: Al guardar una configuración de inferencia, el sistema DEBE notificar al servicio de control de pipelines el estado completado del paso de configuración de inferencias (`CONFIGURE_INFERENCES`) incluyendo exclusivamente las 8 métricas de inferencia (resumen de base de conocimiento, profundidad máxima y las 6 reglas de roles), sin reportar nivel de restricción y sin disparar el paso de descubrimiento de roles (`FIND_ROLES`).
- **FR-005**: El sistema DEBE permitir consultar la configuración de inferencia por identificador de pipeline devolviendo exclusivamente los parámetros de inferencia y objetos de cierre, o reportar recurso no encontrado si no existe.
- **FR-006**: El sistema DEBE leer los objetos biológicos de la base de conocimiento curada en modo solo-lectura reconociendo tanto los roles automáticos derivados de ontologías (`meshRoles`) como los roles confirmados (`confirmedRoles`), además de identificador, identificador de pipeline, nombre, sinónimos y biotipos.
- **FR-007**: Durante la obtención de candidatos a objetos de cierre, la ejecución de la inferencia de pathways y el enriquecimiento de resultados en consultas de pathways, pathways agrupados y grafos de pathways, el sistema DEBE utilizar en modo solo-lectura los roles confirmados (`confirmedRoles`) de la base de conocimiento curada como fuente de verdad de los roles activos de cada objeto biológico, recurriendo a los roles automáticos (`meshRoles`) únicamente cuando los roles confirmados estén vacíos o ausentes.
- **FR-008**: El sistema DEBE eliminar las operaciones de descubrimiento de roles, consulta de objetos biológicos, actualización de objetos biológicos y reinicio de roles de objetos biológicos, por haber sido migradas al servicio propietario de la base de conocimiento.
- **FR-009**: El sistema DEBE eliminar toda integración, cliente y configuración asociada al servicio de ontologías, operando sin ninguna dependencia hacia este.
- **FR-010**: El sistema DEBE preservar sin cambios de contrato las operaciones vigentes de consulta y actualización de objetos de cierre, ejecución de inferencia de pathways, eliminación de pathways, consulta de pathways, consulta de pathways agrupados, marcado de grupos favoritos y consulta de grafos de pathways.
- **FR-011**: Al eliminar los pathways de un pipeline, el sistema DEBE eliminar únicamente los pathways, grupos de pathways y grafos de pathways asociados, garantizando que la base de conocimiento y los roles de los objetos biológicos permanezcan intactos.
- **FR-012**: Al ejecutar la inferencia de pathways, el sistema DEBE consumir todos los eventos biológicos disponibles en la base de conocimiento para el pipeline sin aplicar filtrado por nivel de restricción, aplicando filtrado por objetos únicamente cuando la solicitud de ejecución proporcione explícitamente una lista de objetos restringidos.
- **FR-013**: Al consultar los objetos de cierre de un pipeline, el sistema DEBE devolver la lista de objetos de cierre guardados en la configuración de inferencia filtrada para incluir únicamente aquellos que sigan presentes en la base de conocimiento curada con al menos un rol activo válido (`confirmedRoles`, con respaldo en `meshRoles`).

### Key Entities *(include if feature involves data)*

- **Configuración de Inferencia**: Define las reglas y parámetros de búsqueda de pathways para un pipeline específico. Incluye identificador, identificador de pipeline, indicador de resumen de base de conocimiento, profundidad máxima (1–20), seis listas de roles para reglas de eventos (inicio, intermedios y fin, cada uno con primer y segundo rol) y lista de objetos de cierre. Ya no contiene nivel de restricción ni roles de la base de conocimiento.
- **Objeto Biológico de Base de Conocimiento (solo lectura)**: Representa una entidad biológica curada perteneciente a un pipeline. Incluye identificador, identificador de pipeline, nombre, sinónimos, biotipos, roles automáticos derivados de ontologías (`meshRoles`) y roles confirmados (`confirmedRoles`). El servicio de inferencias solo lee esta entidad y nunca la modifica.
- **Resultados de Inferencia de Pathways**: Conjunto de pathways inferidos, agrupaciones de pathways (con estado de favorito) y grafos de pathways generados para un pipeline a partir de su configuración de inferencia y los roles activos de la base de conocimiento.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: El 100% de las solicitudes de configuración de inferencia válidas sin nivel de restricción se completan exitosamente, persisten únicamente parámetros de inferencia y reportan el paso de configuración de inferencias sin disparar descubrimiento de roles.
- **SC-002**: El 100% de las consultas de objetos de cierre y ejecuciones de inferencia de pathways evalúan los roles confirmados como fuente de verdad, aplicando correctamente el respaldo a roles automáticos en el 100% de los casos donde los roles confirmados estén vacíos.
- **SC-003**: El servicio de inferencias opera con cero referencias activas y cero configuraciones requeridas hacia el servicio de ontologías, y con cero operaciones activas de las cuatro capacidades migradas de gestión de roles de objetos biológicos.
- **SC-004**: El 100% de las ocho operaciones vigentes de objetos de cierre y pathways conservan su comportamiento esperado sin regresiones, y la eliminación de pathways modifica 0 registros de la base de conocimiento.
- **SC-005**: El servicio de inferencias inicia y completa flujos de configuración e inferencia de pathways con el servicio de ontologías completamente ausente o inaccesible, registrando 0 fallos atribuibles a dependencias retiradas.

## Assumptions

- No existen datos productivos persistidos que requieran scripts de migración o compatibilidad retroactiva con los campos retirados (`restrictionLevel`, `roles`).
- El servicio propietario de la base de conocimiento (`pubmed-integration`) ya produce y mantiene los objetos biológicos con los campos `meshRoles` y `confirmedRoles`, y asume la propiedad de las cuatro operaciones de gestión de roles retiradas del servicio de inferencias.
- El servicio de control de pipelines (`config-and-control`) acepta las métricas de finalización del paso `CONFIGURE_INFERENCES` sin el campo `Restriction Level`.
- Los consumidores externos (como la interfaz de usuario o puerta de enlace) se actualizan en paralelo para invocar las cuatro operaciones migradas en `pubmed-integration` y omitir `restrictionLevel` al configurar inferencias.
