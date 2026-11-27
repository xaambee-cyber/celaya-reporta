import SwiftUI
import UIKit

private enum Filtro: String, CaseIterable, Identifiable {
    case todos = "Todos", curso = "En curso", resueltos = "Resueltos"
    var id: String { rawValue }
}

struct MisReportesView: View {
    @Bindable var vm: SeguimientoModelo
    let alAbrir: (String) -> Void
    let alRevisarPendiente: (String) -> Void
    let alReportar: () -> Void
    @State private var filtro: Filtro = .todos
    @State private var entradas = Entradas()
    @Environment(\.tema) private var tema

    var body: some View {
        let reportes = vm.reportes
        let visibles: [Reporte] = {
            switch filtro {
            case .todos: reportes
            case .curso: reportes.filter { !$0.cerrado }
            case .resueltos: reportes.filter(\.cerrado)
            }
        }()
        FondoCelaya(.ciudad) {
            ScrollView {
                LazyVStack(spacing: 12) {
                    if !reportes.isEmpty {
                        Filtros(actual: $filtro, cuentas: [.todos: reportes.count, .curso: reportes.filter { !$0.cerrado }.count, .resueltos: reportes.filter(\.cerrado).count])
                            .padding(.bottom, 4)
                    }
                    if let a = vm.aviso { Aviso(a).entrada(0) }
                    if filtro != .resueltos {
                        ForEach(Array(vm.pendientes.enumerated()), id: \.element.id) { i, p in
                            TarjetaPendiente(p: p, alRevisar: { alRevisarPendiente(p.id) }, alDescartar: { vm.descartarPendiente(p.id) })
                                .entrada(i, entradas: entradas, clave: "p" + p.id)
                        }
                    }
                    ForEach(Array(visibles.enumerated()), id: \.element.id) { i, r in
                        TarjetaReporte(r: r) { alAbrir(r.id) }
                            .entrada(i + vm.pendientes.count, entradas: entradas, clave: r.id)
                    }
                    if vm.cargando && reportes.isEmpty && vm.pendientes.isEmpty {
                        ForEach(0..<3, id: \.self) { _ in TarjetaFantasma().vidrio(RoundedRectangle(cornerRadius: 24, style: .continuous)) }
                    }
                    if reportes.isEmpty && vm.pendientes.isEmpty && !vm.cargando { Vacio(alReportar: alReportar) }
                    if !reportes.isEmpty && visibles.isEmpty {
                        Text(filtro == .resueltos ? "Todavía no se resuelve ninguno. Te avisamos en cuanto pase." : "No tienes reportes en curso.")
                            .estilo(.bodyLarge).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center)
                            .padding(.vertical, 40).padding(.horizontal, 24).entrada(0)
                    }
                }
                .padding(.horizontal, 16).padding(.vertical, 6)
                .animation(.spring(response: 0.4, dampingFraction: 0.85), value: filtro)
            }
            .refreshable { await vm.refrescar() }
        }
        .navigationTitle("Mis reportes")
        .navigationBarTitleDisplayMode(.large)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button { Task { await vm.refrescar() } } label: { Image(systemName: "arrow.clockwise") }.accessibilityLabel("Actualizar")
            }
        }
        .task { await vm.refrescar() }
    }
}

/// Píldoras de vidrio: la elegida se tiñe de guinda y el vidrio "se funde" al cambiar (iOS 26).
private struct Filtros: View {
    @Binding var actual: Filtro
    let cuentas: [Filtro: Int]
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(Filtro.allCases) { f in
                    let elegido = f == actual
                    Button {
                        withAnimation(.spring(response: 0.35, dampingFraction: 0.8)) { actual = f }
                    } label: {
                        HStack(spacing: 6) {
                            Text(f.rawValue).estilo(.labelLarge)
                            Text("\(cuentas[f] ?? 0)").estilo(.labelMedium)
                                .padding(.horizontal, 7).padding(.vertical, 1)
                                .background(Capsule().fill((elegido ? tema.sobrePrimario : tema.sobreSuperficie).opacity(0.14)))
                        }
                        .foregroundStyle(elegido ? tema.sobrePrimario : tema.sobreSuperficie)
                        .padding(.horizontal, 14)
                        .frame(minHeight: acc.toque - 6)
                        .vidrio(Capsule(), tinte: elegido ? tema.primario : nil, interactivo: true)
                    }
                    .buttonStyle(EstiloPresionable(escala: 0.94))
                    .accessibilityAddTraits(elegido ? [.isSelected, .isButton] : .isButton)
                }
            }
            .grupoVidrio(espacio: 8)
            .padding(.vertical, 2)
        }
        .scrollIndicators(.hidden)
    }
}

private struct Vacio: View {
    let alReportar: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 0) {
            PalomaCargando(texto: nil, tam: 120)
            Text("Aún no has reportado nada").estilo(.headlineSmall).foregroundStyle(tema.sobreFondo).padding(.top, 18)
            Text("Cuando reportes, aquí verás tu folio y en qué va: Recibido, En proceso y Resuelto.")
                .estilo(.bodyMedium).foregroundStyle(tema.sobreVariante).multilineTextAlignment(.center).padding(8)
            BotonPrincipal("Reportar ahora", icono: "camera.fill", destacado: true, accion: alReportar).padding(.top, 12)
        }
        .padding(.vertical, 36)
        .entrada(0)
    }
}

struct TarjetaReporte: View {
    let r: Reporte
    let alPulsar: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Tarjeta(alPulsar: alPulsar) {
            HStack(alignment: .top, spacing: 14) {
                IconoIncidencia(id: r.incidencia?.id, grupo: r.incidencia?.grupo, tam: 50)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(alignment: .top) {
                        Text(r.incidencia?.nombre ?? "Reporte").estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie).lineLimit(2)
                        Spacer(minLength: 8)
                        if let folio = r.folio {
                            Text("#\(folio)").estilo(.labelMedium).foregroundStyle(tema.primario)
                                .padding(.horizontal, 8).padding(.vertical, 3)
                                .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(tema.contenedorPrimario))
                        }
                    }
                    Text(domicilio(r.ubicacion)).estilo(.bodySmall).foregroundStyle(tema.sobreVariante).lineLimit(2)
                }
            }
            PasosMini(estatus: r.estatus, estado: r.estado).padding(.top, 14).padding(.bottom, 12)
            HStack {
                ChipEstatus(texto: r.estatusTexto, estatus: r.estatus, estado: r.estado)
                Spacer()
                Text(haceCuanto(r.creado)).estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
            }
            if r.vencido {
                Label("Superó el plazo estimado", systemImage: "clock.badge.exclamationmark").estilo(.labelMedium).foregroundStyle(tema.error).padding(.top, 8)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

private struct TarjetaPendiente: View {
    let p: Pendiente
    let alRevisar: () -> Void
    let alDescartar: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        let listo = p.estado == "listo_para_revisar"
        Tarjeta(alPulsar: listo ? alRevisar : nil) {
            HStack(spacing: 12) {
                Image(systemName: listo ? "checkmark.circle.fill" : "icloud.slash.fill").font(.system(size: 20)).foregroundStyle(tema.secundario)
                    .frame(width: 46, height: 46).background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(tema.contenedorSecundario))
                VStack(alignment: .leading, spacing: 1) {
                    Text(p.estado == "listo_para_revisar" ? "Listo para revisar y enviar" : p.estado == "error" ? "No se pudo analizar" : "Esperando señal")
                        .estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text(p.texto.map { String($0.prefix(80)) } ?? "Reporte con foto").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                    if let e = p.error { Text(e).estilo(.bodySmall).foregroundStyle(tema.error) }
                }
                Spacer(minLength: 0)
                Button(action: alDescartar) { Image(systemName: "trash").foregroundStyle(tema.sobreVariante).frame(width: 44, height: 44) }
                    .accessibilityLabel("Descartar")
            }
            if listo { BotonPrincipal("Revisar y enviar", destacado: true, accion: alRevisar).padding(.top, 10) }
        }
    }
}

struct DetalleView: View {
    @Bindable var vm: SeguimientoModelo
    let id: String
    @State private var encuesta = false
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema
    @Environment(\.openURL) private var abrirURL

    var body: some View {
        let rep = vm.detalle.flatMap { $0.id == id ? $0 : nil }
        FondoCelaya(.suave, tinte: rep.map { colorPaso($0.estatus ?? 1) }) {
            if let rep {
                ScrollView {
                    VStack(spacing: 14) {
                        if let a = vm.aviso { Aviso(a) }
                        CabeceraReporte(rep: rep).entrada(0)
                        if (rep.estatus ?? 0) >= 3 && !rep.encuestaRespondida {
                            Aviso("¿Cómo te atendieron? Son 3 preguntas y ayudan a mejorar el servicio.", tipo: .exito, titulo: rep.estatus == 3 ? "¡Se resolvió!" : "El reporte se cerró") {
                                BotonPrincipal("Responder encuesta", icono: "hand.thumbsup.fill", colorFondo: Paleta.olivo, destacado: true) { encuesta = true }
                            }
                            .entrada(1)
                        }
                        Tarjeta {
                            Text("Seguimiento").estilo(.titleLarge).foregroundStyle(tema.sobreSuperficie).padding(.bottom, 14).accessibilityAddTraits(.isHeader)
                            LineaTiempo(estatus: rep.estatus, eventos: rep.eventos)
                        }
                        .entrada(2)
                        if let nombre = vm.fotosLocales[rep.id], let img = UIImage(contentsOfFile: Almacen.rutaFoto(nombre).path) {
                            ZStack(alignment: .bottomLeading) {
                                Color.clear.aspectRatio(16 / 9, contentMode: .fit).overlay(Image(uiImage: img).resizable().scaledToFill()).clipped()
                                    .accessibilityLabel("Tu foto")
                                Text("Tu foto · rostros y placas difuminados").estilo(.labelMedium).foregroundStyle(.white)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .padding(.horizontal, 14).padding(.vertical, 10)
                                    .background(LinearGradient(colors: [.clear, .black.opacity(0.55)], startPoint: .top, endPoint: .bottom))
                            }
                            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                            .entrada(3)
                        }
                        Tarjeta {
                            Rotulo("Dónde")
                            Text(domicilio(rep.ubicacion)).estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie).padding(.vertical, 8)
                            MapaPin(lat: rep.ubicacion.lat, lng: rep.ubicacion.lng, zoom: 350)
                                .frame(height: 170).clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                            HStack(spacing: 16) {
                                if let u = URL(string: rep.ubicacion.mapsUrl) {
                                    Button { abrirURL(u) } label: { Label("Google Maps", systemImage: "arrow.up.right.square") }
                                }
                                ShareLink(item: "Reporte «\(rep.incidencia?.nombre ?? "")» en Celaya\(rep.folio.map { ", folio \($0)" } ?? ""): \(rep.estatusTexto). \(rep.ubicacion.mapsUrl)") {
                                    Label("Compartir", systemImage: "square.and.arrow.up")
                                }
                            }
                            .estilo(.labelLarge).foregroundStyle(tema.primario).padding(.top, 10)
                        }
                        .entrada(4)
                        if let d = rep.descripcion, !d.isEmpty {
                            Tarjeta {
                                Rotulo("Lo que escribiste")
                                Text(d).estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie).padding(.top, 6)
                            }
                            .entrada(5)
                        }
                        Tarjeta {
                            Rotulo("Historial").padding(.bottom, 6)
                            Historial(eventos: rep.eventos)
                        }
                        .entrada(6)
                    }
                    .padding(.horizontal, 16).padding(.vertical, 6)
                }
                .refreshable { await vm.abrir(id) }
            } else {
                Cargando("Cargando tu reporte…").frame(maxHeight: .infinity)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .principal) {
                VStack(spacing: 0) {
                    Text(rep?.incidencia?.nombre ?? "Reporte").estilo(.titleMedium).lineLimit(1)
                    if let f = rep?.folio { Text("Folio \(f)").estilo(.labelSmall).foregroundStyle(tema.sobreVariante) }
                }
            }
            ToolbarItemGroup(placement: .topBarTrailing) {
                if let rep, acc.leerEnVoz {
                    Button { acc.decir("\(rep.incidencia?.nombre ?? ""). \(rep.estatusTexto). \(rep.observaciones ?? "")") } label: { Image(systemName: "speaker.wave.2.fill") }
                        .accessibilityLabel("Leer en voz alta")
                }
                Button { Task { await vm.abrir(id) } } label: { Image(systemName: "arrow.clockwise") }.accessibilityLabel("Actualizar")
            }
        }
        .task(id: id) { await vm.abrir(id) }
        .sheet(isPresented: $encuesta) {
            EncuestaHoja { e in
                Task {
                    if await vm.responderEncuesta(id, e) { encuesta = false }
                }
            }
        }
    }
}

/// Cabecera del detalle: ícono con halo que late mientras el reporte sigue abierto.
private struct CabeceraReporte: View {
    let rep: Reporte
    @Environment(\.tema) private var tema

    var body: some View {
        let abierto = (rep.estatus ?? 1) < 3
        let color = colorPaso(rep.estatus ?? 1)
        Tarjeta {
            HStack(spacing: 12) {
                ZStack {
                    if abierto {
                        Ciclo(2.4) { p in
                            ZStack {
                                ForEach(0..<2, id: \.self) { k in
                                    let f = (p + Double(k) * 0.5).truncatingRemainder(dividingBy: 1)
                                    Circle().fill(color.opacity((1 - f) * 0.35)).frame(width: 78 * (0.62 + f * 0.38), height: 78 * (0.62 + f * 0.38))
                                }
                            }
                        }
                    }
                    IconoIncidencia(id: rep.incidencia?.id, grupo: rep.incidencia?.grupo, tam: 58)
                }
                .frame(width: 78, height: 78)
                VStack(alignment: .leading, spacing: 2) {
                    ChipEstatus(texto: rep.estatusTexto, estatus: rep.estatus, estado: rep.estado)
                    Text(rep.incidencia?.area ?? "").estilo(.titleSmall).foregroundStyle(tema.sobreSuperficie).padding(.top, 6)
                    Text([rep.folio.map { "Folio \($0)" }, haceCuanto(rep.creado)].compactMap { $0 }.joined(separator: " · "))
                        .estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
            }
            if abierto, let a = avancePlazo(rep.creado, rep.plazoDias) {
                BarraPlazo(dia: a.dia, de: a.de, fraccion: a.fraccion, vencido: a.vencido).padding(.top, 18)
            }
            if rep.vecinosSumados > 0 {
                Label(rep.vecinosSumados == 1 ? "1 vecino más reportó lo mismo" : "\(rep.vecinosSumados) vecinos más reportaron lo mismo", systemImage: "person.2.fill")
                    .estilo(.bodyMedium).foregroundStyle(tema.sobreContenedorPrimario)
                    .padding(.horizontal, 12).padding(.vertical, 8)
                    .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(tema.contenedorPrimario.opacity(0.6)))
                    .padding(.top, 14)
            }
        }
    }
}

/// Las mismas 3 preguntas del portal del municipio, ahora en el celular.
private struct EncuestaHoja: View {
    let alEnviar: (Encuesta) -> Void
    @State private var rapidez: String?
    @State private var calidad: String?
    @State private var atencion: String?
    @Environment(\.tema) private var tema

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("¿Cómo te atendieron?").estilo(.headlineSmall).foregroundStyle(tema.sobreSuperficie)
                pregunta("La atención fue…", [("Rapido", "Rápida"), ("Lento", "Lenta")], $rapidez)
                pregunta("La reparación quedó…", ["Excelente", "Satisfactoria", "Regular", "Puede ser mejor", "Inadecuada"].map { ($0, $0) }, $calidad)
                pregunta("El trato del personal fue…", ["Excelente", "Satisfactoria", "Regular", "Puede mejorar", "Inadecuado"].map { ($0, $0) }, $atencion)
                BotonPrincipal("Enviar", habilitado: rapidez != nil && calidad != nil && atencion != nil) {
                    if let rapidez, let calidad, let atencion { alEnviar(Encuesta(rapidez: rapidez, calidad: calidad, atencion: atencion)) }
                }
            }
            .padding(20)
        }
        .presentationDetents([.medium, .large])
    }

    private func pregunta(_ texto: String, _ opciones: [(String, String)], _ elegido: Binding<String?>) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(texto).estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
            Fluir(espacio: 8) {
                ForEach(opciones, id: \.0) { valor, etiqueta in
                    Chip(texto: etiqueta, elegido: elegido.wrappedValue == valor) { elegido.wrappedValue = valor }
                }
            }
        }
    }
}

struct CercaView: View {
    @Bindable var vm: SeguimientoModelo
    @State private var entradas = Entradas()
    @Environment(\.tema) private var tema

    var body: some View {
        FondoCelaya(.ciudad) {
            if let l = vm.cercanos {
                ScrollView {
                    LazyVStack(spacing: 12) {
                        if let a = vm.aviso { Aviso(a) }
                        if l.isEmpty {
                            VStack(spacing: 0) {
                                PalomaCargando(texto: nil, tam: 110)
                                Text("Tu colonia va bien").estilo(.headlineSmall).foregroundStyle(tema.sobreFondo).padding(.top, 16)
                                Text("No hay reportes abiertos cerca de ti.").estilo(.bodyLarge).foregroundStyle(tema.sobreVariante)
                            }
                            .padding(.vertical, 40)
                            .entrada(0)
                        }
                        ForEach(Array(l.enumerated()), id: \.element.id) { i, c in
                            TarjetaCercano(c: c) { Task { await vm.sumarme(c.reporteId) } }
                                .entrada(i, entradas: entradas, clave: c.reporteId)
                        }
                    }
                    .padding(.horizontal, 16).padding(.vertical, 6)
                }
                .refreshable { await vm.buscarCercanos() }
            } else {
                Cargando("Buscando reportes cerca…").frame(maxHeight: .infinity)
            }
        }
        .navigationTitle("Cerca de ti")
        .navigationBarTitleDisplayMode(.large)
        .task { await vm.buscarCercanos() }
    }
}

private struct TarjetaCercano: View {
    let c: CercanoMapa
    let alSumarme: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Tarjeta {
            HStack(spacing: 12) {
                IconoIncidencia(id: c.incidencia?.id, grupo: c.incidencia?.grupo, tam: 48)
                VStack(alignment: .leading, spacing: 1) {
                    Text(c.incidencia?.nombre ?? "Reporte").estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text(haceCuanto(c.creado) + (c.folio.map { " · folio \($0)" } ?? "")).estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
                Spacer(minLength: 0)
                VStack(spacing: 0) {
                    Text("\(c.distanciaM)").estilo(.titleMedium)
                    Text("metros").estilo(.labelSmall)
                }
                .foregroundStyle(tema.sobreContenedorPrimario)
                .padding(.horizontal, 10).padding(.vertical, 6)
                .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(tema.contenedorPrimario))
            }
            PasosMini(estatus: c.estatus ?? 1).padding(.top, 12).padding(.bottom, 10)
            ChipEstatus(texto: ["Recibido", "Recibido", "En proceso", "Resuelto", "No procede"][min(max(c.estatus ?? 1, 0), 4)], estatus: c.estatus ?? 1)
            Group {
                if !c.loSigo {
                    BotonSecundario("Yo también lo vi: sumarme", icono: "person.2.fill", accion: alSumarme).padding(.top, 10)
                } else {
                    Label("Ya lo sigues: te avisamos cuando cambie", systemImage: "checkmark.circle.fill")
                        .estilo(.labelLarge).foregroundStyle(tema.terciario).padding(.top, 12)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.4, dampingFraction: 0.7), value: c.loSigo)
        }
    }
}
