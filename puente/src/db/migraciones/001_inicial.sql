-- Celaya Reporta · esquema inicial
-- Regla de oro: el SIAC es la fuente de verdad del reporte. Esto es un ESPEJO MÍNIMO
-- de lo que el SIAC no guarda (dueño del folio, foto, coordenadas, IA, avisos, encuesta).
-- Nunca se guardan nombre, teléfono ni correo del vecino: viajan cifrados en la cola
-- (envio_siac.contacto_cifrado) y se borran en cuanto el SIAC devuelve folio.

-- ───────────── Catálogos (copia limpia del SIAC)
CREATE TABLE catalogo_area (
  clave         integer PRIMARY KEY,
  nombre        text NOT NULL,
  nombre_limpio text NOT NULL,
  activo        boolean NOT NULL DEFAULT true,
  actualizado   timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE catalogo_servicio (
  clave         integer PRIMARY KEY,
  area_clave    integer NOT NULL,
  servicio      text NOT NULL,
  descripcion   text,
  tiempo_dias   integer,
  direccion     text,
  departamento  text,
  es_incidencia boolean NOT NULL DEFAULT true,
  activo        boolean NOT NULL DEFAULT true
);
CREATE INDEX catalogo_servicio_area ON catalogo_servicio (area_clave);

CREATE TABLE catalogo_colonia (
  clave       integer PRIMARY KEY,
  nombre      text NOT NULL,
  nombre_norm text NOT NULL,
  lat         double precision,
  lng         double precision,
  activo      boolean NOT NULL DEFAULT true
);

CREATE TABLE taxonomia (
  id            text PRIMARY KEY,
  nombre        text NOT NULL,
  canal         text NOT NULL,
  area_clave    integer,
  servicio_clave integer,
  urgencia_base text NOT NULL,
  plazo_dias    integer
);

-- ───────────── Núcleo
CREATE TABLE dispositivo (
  id            text PRIMARY KEY,
  llave_publica text NOT NULL UNIQUE,
  plataforma    text NOT NULL,
  modelo        text,
  atestado      boolean NOT NULL DEFAULT false,
  creado        timestamptz NOT NULL DEFAULT now(),
  ultimo_uso    timestamptz NOT NULL DEFAULT now()
);

-- Lo que la IA propuso antes de que el vecino confirme. Caduca en 24 h.
CREATE TABLE borrador (
  id             text PRIMARY KEY,
  dispositivo_id text NOT NULL REFERENCES dispositivo(id) ON DELETE CASCADE,
  texto          text,
  lat            double precision NOT NULL,
  lng            double precision NOT NULL,
  precision_m    double precision,
  en_el_lugar    boolean NOT NULL DEFAULT true,
  propuesta      jsonb NOT NULL,
  evidencia_id   text,
  creado         timestamptz NOT NULL DEFAULT now(),
  expira         timestamptz NOT NULL
);

CREATE TABLE cluster (
  id              text PRIMARY KEY,
  taxonomia_id    text NOT NULL,
  lat             double precision NOT NULL,
  lng             double precision NOT NULL,
  num_reportes    integer NOT NULL DEFAULT 1,
  folio_principal text,
  creado          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE reporte (
  id               text PRIMARY KEY,
  dispositivo_id   text REFERENCES dispositivo(id) ON DELETE SET NULL,
  idempotencia     text NOT NULL UNIQUE,
  borrador_id      text,
  folio_siac       text,
  -- borrador | enviando | enviado | verificando | fallido | esperando_clave
  estado_local     text NOT NULL,
  estatus_siac     integer,
  estatus_texto    text,
  observaciones    text,
  taxonomia_id     text NOT NULL,
  area_clave       integer,
  servicio_clave   integer,
  colonia_clave    integer,
  colonia_nombre   text,
  calle            text,
  numero           text,
  entre1           text,
  entre2           text,
  descripcion      text,
  lat              double precision NOT NULL,
  lng              double precision NOT NULL,
  precision_m      double precision,
  en_el_lugar      boolean NOT NULL DEFAULT true,
  maps_url         text NOT NULL,
  peticion_enviada text,
  prioridad        text NOT NULL,
  plazo_dias       integer,
  confianza_ia     double precision,
  corregido        boolean NOT NULL DEFAULT false,
  cluster_id       text REFERENCES cluster(id) ON DELETE SET NULL,
  token_publico    text NOT NULL UNIQUE,
  creado           timestamptz NOT NULL DEFAULT now(),
  actualizado      timestamptz NOT NULL DEFAULT now(),
  ultima_consulta  timestamptz,
  proxima_consulta timestamptz
);
CREATE INDEX reporte_dispositivo ON reporte (dispositivo_id);
CREATE INDEX reporte_lugar ON reporte (lat, lng);
CREATE INDEX reporte_sondeo ON reporte (proxima_consulta) WHERE folio_siac IS NOT NULL;

CREATE TABLE reporte_evento (
  id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  reporte_id    text NOT NULL REFERENCES reporte(id) ON DELETE CASCADE,
  origen        text NOT NULL,            -- app | siac
  estatus       integer,
  texto         text NOT NULL,
  observaciones text,
  fecha_siac    timestamptz,
  fecha         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX reporte_evento_reporte ON reporte_evento (reporte_id);

CREATE TABLE evidencia (
  id                  text PRIMARY KEY,
  borrador_id         text,
  reporte_id          text REFERENCES reporte(id) ON DELETE CASCADE,
  ruta                text NOT NULL,
  sha256              text NOT NULL,
  bytes               integer NOT NULL,
  difuminada          boolean NOT NULL DEFAULT false,
  alerta_autenticidad text,
  creada              timestamptz NOT NULL DEFAULT now(),
  expira              timestamptz NOT NULL
);

CREATE TABLE suscripcion (
  dispositivo_id text NOT NULL REFERENCES dispositivo(id) ON DELETE CASCADE,
  reporte_id     text NOT NULL REFERENCES reporte(id) ON DELETE CASCADE,
  desde          timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (dispositivo_id, reporte_id)
);

-- ───────────── IA (auditable)
CREATE TABLE clasificacion_ia (
  id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  borrador_id     text,
  reporte_id      text,
  etapa           text NOT NULL,   -- principal | escala
  proveedor       text NOT NULL,   -- gemini | simulado
  modelo          text NOT NULL,
  version_prompt  text NOT NULL,
  confianza       double precision,
  latencia_ms     integer NOT NULL,
  tokens_entrada  integer,
  tokens_salida   integer,
  costo_usd       double precision,
  salida          jsonb,
  error           text,
  creada          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX clasificacion_ia_borrador ON clasificacion_ia (borrador_id);

CREATE TABLE correccion (
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  reporte_id text NOT NULL REFERENCES reporte(id) ON DELETE CASCADE,
  campo      text NOT NULL,
  ia         text,
  final      text,
  creada     timestamptz NOT NULL DEFAULT now()
);

-- ───────────── Operación
CREATE TABLE envio_siac (
  id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  reporte_id        text NOT NULL UNIQUE REFERENCES reporte(id) ON DELETE CASCADE,
  -- pendiente | enviando | enviado | incierto | fallido | esperando_clave
  estado            text NOT NULL,
  intentos          integer NOT NULL DEFAULT 0,
  siguiente_intento timestamptz NOT NULL DEFAULT now(),
  contacto_cifrado  text,
  ultimo_error      text,
  creado            timestamptz NOT NULL DEFAULT now(),
  actualizado       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX envio_siac_pendientes ON envio_siac (estado, siguiente_intento);

CREATE TABLE encuesta (
  id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  reporte_id     text NOT NULL REFERENCES reporte(id) ON DELETE CASCADE,
  dispositivo_id text NOT NULL REFERENCES dispositivo(id) ON DELETE CASCADE,
  rapidez        text NOT NULL,
  calidad        text NOT NULL,
  atencion       text NOT NULL,
  creada         timestamptz NOT NULL DEFAULT now(),
  UNIQUE (reporte_id, dispositivo_id)
);
