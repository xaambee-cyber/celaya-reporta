import SwiftUI

/// "Revisa y envía": todo lo que propuso la IA, y TODO se puede editar.
struct RevisarView: View {
    @Bindable var vm: ReportarModelo
    let alVolver: () -> Void
    let alOtraFoto: () -> Void
    let alVerGuia: (String) -> Void
    @State private var elegirIncidencia = false
    @State private var elegirColonia = false
    @Environment(\.tema) private var tema
    @Environment(\.openURL) private var abrirURL

    var body: some View {
        let b = vm.borrador
        let prop = b.propuesta
        let externo = prop?.tipo == "externo" && b.incidencia == nil
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                // Emergencia
                if prop?.alertaEmergencia == true {
                    Aviso("Si hay riesgo para alguien, llama al 911 ahora. Este reporte no sustituye una emergencia.", tipo: .error, titulo: "¿Es una emergencia?") {
                        BotonPrincipal("Llamar al 911", icono: "phone.fill", colorFondo: Paleta.rojo) { llamar("911") }
                    }
                }
                // Lo que dijo la IA
                if let prop { CabeceraIa(p: prop, elegida: b.incidencia).entrada(0) }

                // No es del municipio: guía de JUMAPA, CFE o 911
                if externo, let g = prop?.guia {
                    GuiaRapida(id: g) { alVerGuia(g) }.entrada(1)
                    Button("No es eso: elegir otro problema") { elegirIncidencia = true }.foregroundStyle(tema.primario)
                }

                // Pregunta de un toque
                if let prop, ["pregunta", "no_incidencia", "foto_ilegible", "foto_dudosa"].contains(prop.tipo), b.incidencia == nil {
                    Tarjeta {
                        Text(prop.alternativas.isEmpty ? "Elige qué problema es" : "¿Cuál de estas es?").estilo(.titleLarge).foregroundStyle(tema.sobreSuperficie)
                            .padding(.bottom, 10)
                        VStack(spacing: 8) {
                            ForEach(prop.alternativas) { alt in OpcionIncidencia(i: alt) { vm.elegirIncidencia(alt) } }
                            BotonSecundario("Otro problema…", icono: "magnifyingglass") { elegirIncidencia = true }
                            if prop.tipo == "foto_ilegible" || prop.tipo == "foto_dudosa" {
                                BotonSecundario("Tomar otra foto", icono: "camera.fill", accion: alOtraFoto)
                            }
                        }
                    }
                    .entrada(1)
                }

                // Ya hay un reporte igual aquí
                if let prop, let cerc = prop.cercanos.first, b.incidencia?.id == prop.incidencia?.id {
                    Tarjeta {
                        Label("Ya hay un reporte igual aquí", systemImage: "person.2.fill").estilo(.titleMedium).foregroundStyle(tema.primario)
                        Text("\(cerc.incidencia) a \(cerc.distanciaM) m\(cerc.folio.map { " · folio \($0)" } ?? ""). Si te sumas, te avisamos lo mismo y no se duplica el trabajo de la cuadrilla.")
                            .estilo(.bodyMedium).foregroundStyle(tema.sobreSuperficie).padding(.vertical, 8)
                        BotonPrincipal("Sumarme a ese reporte", icono: "person.2.fill") { vm.sumarme(cerc.reporteId) }
                        Text("Si es otro, envía el tuyo abajo.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 6)
                    }
                }

                // Foto
                if let foto = b.foto, b.usarFoto {
                    ZStack(alignment: .bottomLeading) {
                        Color.clear.aspectRatio(16 / 9, contentMode: .fit)
                            .overlay(Image(uiImage: foto.vista).resizable().scaledToFill()).clipped()
                            .accessibilityLabel("Foto del problema")
                        Label(etiquetaPrivacidad(foto.rostros, foto.placas), systemImage: "eye.slash.fill")
                            .estilo(.labelSmall).foregroundStyle(tema.sobreSuperficie)
                            .padding(.horizontal, 10).padding(.vertical, 5)
                            .vidrio(Capsule(), tinte: tema.superficie.opacity(0.6))
                            .padding(10)
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                    .entrada(1)
                }

                if !externo {
                    seccionQue(b).entrada(2)
                    seccionDonde(b).entrada(3)
                    Tarjeta {
                        Rotulo("Detalles para la cuadrilla (opcional)").padding(.bottom, 8)
                        CampoTexto(nil, texto: Binding(get: { vm.borrador.descripcion }, set: { vm.ponerDescripcion($0) }),
                                   pista: "Ej. frente a la tienda, la lámpara del poste de concreto", lineas: 2...6, conDictado: true)
                    }
                    .entrada(4)
                    seccionContacto(b).entrada(5)
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 8)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(FondoSuave())
        .safeAreaInset(edge: .bottom) {
            if !externo {
                VStack(spacing: 8) {
                    if let f = b.faltante { Text(f).estilo(.bodyMedium).foregroundStyle(tema.error) }
                    BotonPrincipal("Enviar reporte", icono: "paperplane.fill", habilitado: b.faltante == nil, cargando: vm.fase == .enviando, destacado: true) { vm.enviar() }
                }
                .padding(16)
                .background(.bar)
            }
        }
        .navigationBarBackButtonHidden()
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button(action: alVolver) { Image(systemName: "chevron.left").fontWeight(.semibold) }.accessibilityLabel("Volver")
            }
            ToolbarItem(placement: .principal) {
                VStack(spacing: 0) {
                    Text("Revisa y envía").estilo(.titleMedium)
                    if let ia = prop?.ia, ia.simulada || ia.degradada {
                        Text(ia.proveedor == "demo" ? "Modo demostración: sin servidor (IA de ejemplo)" : ia.simulada ? "IA simulada (el servidor no tiene llave de Gemini)" : "IA de respaldo")
                            .estilo(.labelSmall).foregroundStyle(tema.sobreVariante)
                    }
                }
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $elegirIncidencia) {
            SelectorLista(titulo: "¿Qué problema es?",
                          opciones: vm.incidencias.map { OpcionSelector(id: $0.id, titulo: $0.nombre, grupo: $0.grupo, subtitulo: $0.area, icono: iconoDe($0.id)) },
                          pista: "Ej. lámpara, bache, basura") { o in
                guard let i = vm.incidencias.first(where: { $0.id == o.id }) else { return }
                if i.canal == "siac" { vm.elegirIncidencia(i) } else { alVerGuia(i.canal == "jumapa" ? "jumapa" : i.canal == "cfe" ? "cfe" : "911") }
            }
        }
        .sheet(isPresented: $elegirColonia) {
            SelectorLista(titulo: "Elige la colonia", opciones: vm.colonias.map { OpcionSelector(id: String($0.clave), titulo: nombreBonito($0.nombre)) },
                          pista: "Escribe el nombre de la colonia") { o in
                if let cl = vm.colonias.first(where: { String($0.clave) == o.id }) { vm.elegirColonia(cl) }
            }
        }
    }

    // MARK: Qué

    private func seccionQue(_ b: Borrador) -> some View {
        Tarjeta {
            Rotulo("Qué")
            if let inc = b.incidencia {
                Button { elegirIncidencia = true } label: {
                    HStack(spacing: 12) {
                        IconoIncidencia(id: inc.id, grupo: inc.grupo)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(inc.nombre).estilo(.titleLarge).foregroundStyle(tema.sobreSuperficie)
                            Text(inc.area ?? inc.grupo).estilo(.bodyMedium).foregroundStyle(tema.sobreVariante)
                        }
                        Spacer()
                        Image(systemName: "pencil").foregroundStyle(tema.primario).frame(width: 40, height: 40).vidrio(Circle(), interactivo: true)
                    }
                    .padding(.top, 8)
                }
                .buttonStyle(EstiloPresionable())
                .accessibilityHint("Toca para cambiar el problema")
                Label(textoPlazo(inc.plazoDias), systemImage: "clock").estilo(.titleSmall).foregroundStyle(tema.secundario).padding(.top, 10)
                if !inc.disponible {
                    Aviso("El sistema de pruebas del municipio aún no tiene este tipo de reporte. Se guardará y se enviará cuando lo habiliten.", tipo: .alerta)
                        .padding(.top, 10)
                }
            } else {
                BotonSecundario("Elegir el problema", icono: "magnifyingglass") { elegirIncidencia = true }.padding(.top, 8)
            }
        }
    }

    // MARK: Dónde

    private func seccionDonde(_ b: Borrador) -> some View {
        Tarjeta {
            Rotulo("Dónde")
            if let p = b.punto {
                MapaPin(lat: p.lat, lng: p.lng, interactivo: true) { la, ln in vm.moverPin(la, ln) }
                    .frame(height: 190)
                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .padding(.top, 8)
                Text("Mueve el mapa si el pin no quedó justo en el lugar.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 6)
            }
            VStack(spacing: 10) {
                CampoTexto("Calle", texto: Binding(get: { vm.borrador.calle }, set: { vm.ponerCalle($0) }))
                HStack(spacing: 10) {
                    CampoTexto("Número", texto: Binding(get: { vm.borrador.numero }, set: { vm.ponerNumero($0) })).frame(maxWidth: 110)
                    CampoTexto("Entre calle", texto: Binding(get: { vm.borrador.entre1 }, set: { vm.ponerEntre1($0) }))
                }
                CampoTexto("Y la calle", texto: Binding(get: { vm.borrador.entre2 }, set: { vm.ponerEntre2($0) }))
            }
            .padding(.top, 10)
            Text("Colonia").estilo(.titleSmall).foregroundStyle(tema.sobreSuperficie).padding(.top, 12)
            Fluir(espacio: 8) {
                let opciones = ([b.colonia].compactMap { $0 } + b.coloniasSugeridas).reduce(into: [ColoniaSimple]()) { r, c in if !r.contains(where: { $0.clave == c.clave }) { r.append(c) } }
                ForEach(opciones) { cl in
                    Chip(texto: nombreBonito(cl.nombre), elegido: b.colonia?.clave == cl.clave) { vm.elegirColonia(cl) }
                }
                Chip(texto: "Buscar otra", icono: "magnifyingglass", elegido: false) { elegirColonia = true }
            }
            .padding(.top, 6)
            .grupoVidrio(espacio: 8)
            if let url = vm.mapsUrl, let u = URL(string: url) {
                Button { abrirURL(u) } label: {
                    Label("Ver en Google Maps", systemImage: "arrow.up.right.square").estilo(.labelLarge).foregroundStyle(tema.primario)
                }
                .padding(.top, 10)
            }
        }
    }

    // MARK: Contacto

    private func seccionContacto(_ b: Borrador) -> some View {
        Tarjeta {
            Toggle(isOn: Binding(get: { vm.borrador.enviarContacto }, set: { vm.borrador.enviarContacto = $0 })) {
                VStack(alignment: .leading, spacing: 1) {
                    Text("Que el municipio pueda contactarme").estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text("Opcional. Se guardan cifrados en tu teléfono.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
            }
            .tint(tema.primario)
            if b.enviarContacto {
                VStack(spacing: 10) {
                    CampoTexto("Nombre", texto: Binding(get: { vm.borrador.contacto.nombre ?? "" }, set: { vm.borrador.contacto.nombre = String($0.prefix(120)) }))
                    CampoTexto("Teléfono", texto: Binding(get: { vm.borrador.contacto.telefono ?? "" }, set: { vm.borrador.contacto.telefono = String($0.prefix(20)) }), teclado: .phonePad)
                    CampoTexto("Correo", texto: Binding(get: { vm.borrador.contacto.correo ?? "" }, set: { vm.borrador.contacto.correo = String($0.prefix(120)) }), teclado: .emailAddress)
                    CampoTexto("Tu domicilio", texto: Binding(get: { vm.borrador.contacto.domicilio ?? "" }, set: { vm.borrador.contacto.domicilio = String($0.prefix(200)) }))
                }
                .padding(.top, 10)
                .transition(.opacity.combined(with: .move(edge: .top)))
            }
            Label("La IA nunca ve tus datos. El servidor no los guarda: van directo al municipio.", systemImage: "lock.fill")
                .estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 10)
        }
        .animation(.easeInOut(duration: 0.25), value: b.enviarContacto)
    }
}

/// Lo que dijo la IA. Con propuesta: tarjeta guinda con un anillo de confianza que se dibuja.
private struct CabeceraIa: View {
    let p: Propuesta
    let elegida: IncidenciaDto?

    var body: some View {
        let titulo: String
        let tipo: TipoAviso
        switch p.tipo {
        case "propuesta":
            tipo = p.requiereConfirmacion ? .alerta : .exito
            titulo = p.requiereConfirmacion ? "Creemos que es esto: confírmalo" : "Lo reconocimos"
        case "foto_ilegible": tipo = .alerta; titulo = "La foto no se ve bien"
        case "foto_dudosa": tipo = .alerta; titulo = "No reconocimos la foto"
        case "externo": tipo = .info; titulo = "No lo atiende el municipio"
        case "no_incidencia": tipo = .info; titulo = "No parece un problema de servicio público"
        default: tipo = .info; titulo = "Ayúdanos a elegir"
        }
        return Group {
            if (elegida != nil && p.tipo != "propuesta") || p.tipo == "pregunta" {
                EmptyView()
            } else if p.tipo == "propuesta" && p.confianza > 0 {
                TarjetaIa(titulo: titulo, p: p)
            } else {
                Aviso(p.mensaje, tipo: tipo, titulo: titulo)
            }
        }
    }
}

private struct TarjetaIa: View {
    let titulo: String
    let p: Propuesta

    var body: some View {
        let color = p.requiereConfirmacion ? Paleta.dorado : Paleta.verdeMenta
        HStack(spacing: 14) {
            Progreso(1.2, retraso: 0.2) { a in
                ZStack {
                    Circle().stroke(.white.opacity(0.16), lineWidth: 6)
                    Circle().trim(from: 0, to: p.confianza * a).stroke(color, style: StrokeStyle(lineWidth: 6, lineCap: .round)).rotationEffect(.degrees(-90))
                    Text("\(Int(p.confianza * a * 100))%").estilo(.titleMedium).foregroundStyle(.white).monospacedDigit()
                }
                .padding(3)
            }
            .frame(width: 70, height: 70)
            VStack(alignment: .leading, spacing: 2) {
                Text("INTELIGENCIA ARTIFICIAL").estilo(.labelSmall).foregroundStyle(Paleta.doradoSuave)
                Text(titulo).estilo(.titleLarge).foregroundStyle(.white)
                Text(p.mensaje).estilo(.bodyMedium).foregroundStyle(.white.opacity(0.88))
                if !p.motivo.isEmpty { Text(p.motivo).estilo(.bodySmall).foregroundStyle(.white.opacity(0.7)).padding(.top, 2) }
            }
            Spacer(minLength: 0)
        }
        .padding(16)
        .background(FondoGuinda(arcos: false))
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        .sombraCalida(4)
        .accessibilityElement(children: .combine)
    }
}

private struct OpcionIncidencia: View {
    let i: IncidenciaDto
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Button(action: accion) {
            HStack(spacing: 12) {
                IconoIncidencia(id: i.id, grupo: i.grupo, tam: 42)
                VStack(alignment: .leading, spacing: 1) {
                    Text(i.nombre).estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text(i.area ?? i.grupo).estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
                Spacer(minLength: 0)
            }
            .padding(12)
            .vidrio(RoundedRectangle(cornerRadius: 16, style: .continuous), interactivo: true)
        }
        .buttonStyle(EstiloPresionable())
    }
}

/// Píldora elegible (colonias, filtros de la encuesta).
struct Chip: View {
    let texto: String
    var icono: String?
    let elegido: Bool
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Button(action: accion) {
            HStack(spacing: 6) {
                if elegido { Image(systemName: "checkmark").font(.system(size: 12, weight: .bold)) }
                if let icono { Image(systemName: icono).font(.system(size: 13, weight: .semibold)) }
                Text(texto).estilo(.labelMedium)
            }
            .foregroundStyle(elegido ? tema.sobreContenedorPrimario : tema.sobreSuperficie)
            .padding(.horizontal, 12).padding(.vertical, 8)
            .vidrio(Capsule(), tinte: elegido ? tema.contenedorPrimario : nil, interactivo: true)
        }
        .buttonStyle(EstiloPresionable(escala: 0.95))
        .animation(.easeOut(duration: 0.2), value: elegido)
        .accessibilityAddTraits(elegido ? [.isSelected, .isButton] : .isButton)
    }
}

/// Acomoda piezas en renglones que se parten solos (como FlowRow de Android).
struct Fluir: Layout {
    var espacio: CGFloat = 8

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let ancho = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, alto: CGFloat = 0, maxX: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > 0 && x + t.width > ancho { x = 0; y += alto + espacio; alto = 0 }
            x += t.width + espacio
            maxX = max(maxX, x - espacio)
            alto = max(alto, t.height)
        }
        return CGSize(width: proposal.width ?? maxX, height: y + alto)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, alto: CGFloat = 0
        for s in subviews {
            let t = s.sizeThatFits(.unspecified)
            if x > bounds.minX && x + t.width > bounds.maxX { x = bounds.minX; y += alto + espacio; alto = 0 }
            s.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(t))
            x += t.width + espacio
            alto = max(alto, t.height)
        }
    }
}
