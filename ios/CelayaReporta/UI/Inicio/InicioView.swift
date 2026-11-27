import SwiftUI

let pasosGuiaInicio = [
    PasoGuia(id: "reportar", titulo: "Reporta con una foto", texto: "Toca aquí, apunta al problema y toma la foto. La app reconoce qué es y a quién le toca."),
    PasoGuia(id: "texto", titulo: "¿Sin foto?", texto: "Si ya no estás en el lugar o prefieres no tomar foto, escríbelo o díctalo con tu voz."),
    PasoGuia(id: "mis", titulo: "Tus reportes", texto: "Aquí ves tus folios y en qué va cada uno: Recibido, En proceso o Resuelto."),
    PasoGuia(id: "cerca", titulo: "Cerca de ti", texto: "Mira lo que ya reportaron tus vecinos y súmate en vez de repetirlo."),
    PasoGuia(id: "guias", titulo: "Agua, luz y emergencias", texto: "Fugas, luz de casa o una emergencia no los atiende el municipio. Aquí te decimos a quién llamar."),
    PasoGuia(id: "ajustes", titulo: "Para todos", texto: "Letra grande, leer en voz alta, alto contraste y modo oscuro. Puedes ver esta guía otra vez desde aquí."),
]

struct InicioView: View {
    let resumen: ResumenInicio
    let alReportar: () -> Void
    let alTexto: () -> Void
    let alMisReportes: () -> Void
    let alCerca: () -> Void
    let alGuias: () -> Void
    let alAjustes: () -> Void
    let alAyuda: () -> Void
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    var body: some View {
        FondoCelaya(.palomas) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    // Logo oficial (siempre sobre blanco, también en modo oscuro).
                    HStack(spacing: 6) {
                        LogoOficial().frame(width: 142)
                            .padding(.horizontal, 10).padding(.vertical, 7)
                            .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(.white))
                            .sombraCalida(2)
                            .entrada(0)
                        Spacer()
                        BotonRedondo(icono: "questionmark", descripcion: "Ver la guía", accion: alAyuda)
                        BotonRedondo(icono: "gearshape.fill", descripcion: "Ajustes y accesibilidad", accion: alAjustes).objetivoGuia("ajustes")
                    }
                    .grupoVidrio()
                    .padding(.horizontal, 16).padding(.top, 8)

                    Saludo().padding(.horizontal, 20).padding(.top, 18).padding(.bottom, 12).entrada(1)

                    Heroe(demo: resumen.demo, alReportar: alReportar, alTexto: alTexto).padding(.horizontal, 16).entrada(2)

                    VStack(spacing: 14) {
                        if resumen.sinSenal + resumen.listos > 0 { AvisoPendientes(r: resumen, accion: alMisReportes).entrada(3) }
                        TusReportes(r: resumen, accion: alMisReportes).objetivoGuia("mis").entrada(4)
                        HStack(spacing: 14) {
                            MosaicoCerca(accion: alCerca).objetivoGuia("cerca").entrada(5)
                            MosaicoEmergencias(accion: alGuias).objetivoGuia("guias").entrada(6)
                        }
                        HStack(alignment: .top, spacing: 8) {
                            Image(systemName: "lock.fill").font(.system(size: 13)).foregroundStyle(tema.sobreVariante).padding(.top, 2)
                            Text("Tus reportes llegan al Sistema de Atención Ciudadana (SIAC) del municipio. Tus datos de contacto son opcionales y la IA nunca los ve.")
                                .estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                        }
                        .padding(.horizontal, 4).padding(.vertical, 6)
                        .entrada(7)
                    }
                    .padding(.horizontal, 16).padding(.top, 16).padding(.bottom, 24)
                }
            }
            .scrollIndicators(.hidden)
        }
    }
}

private struct BotonRedondo: View {
    let icono: String
    let descripcion: String
    let accion: () -> Void
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    var body: some View {
        Button(action: accion) {
            Image(systemName: icono)
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(tema.primario)
                .frame(width: acc.toque, height: acc.toque)
                .vidrio(Circle(), interactivo: true)
        }
        .buttonStyle(EstiloPresionable(escala: 0.9))
        .accessibilityLabel(descripcion)
    }
}

private struct Saludo: View {
    @Environment(\.tema) private var tema
    private let ahora = Date()

    var body: some View {
        let hora = Calendar.current.component(.hour, from: ahora)
        let saludo = hora >= 5 && hora < 12 ? "Buenos días" : hora >= 12 && hora < 19 ? "Buenas tardes" : "Buenas noches"
        let f = DateFormatter()
        f.locale = esMX
        f.dateFormat = "EEEE d 'de' MMMM"
        let fecha = f.string(from: ahora)
        return VStack(alignment: .leading, spacing: 2) {
            Text(saludo).estilo(.headlineMedium).foregroundStyle(tema.sobreFondo).accessibilityAddTraits(.isHeader)
            HStack(spacing: 8) {
                Circle().fill(Paleta.dorado).frame(width: 6, height: 6)
                Text("\(fecha.prefix(1).uppercased() + fecha.dropFirst()) · Celaya, Gto.").estilo(.bodyMedium).foregroundStyle(tema.sobreVariante)
            }
        }
    }
}

/// Tarjeta guinda: la paloma oficial llega volando y se queda planeando.
private struct Heroe: View {
    let demo: Bool
    let alReportar: () -> Void
    let alTexto: () -> Void
    @Environment(\.acc) private var acc

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Progreso(1.4, retraso: 0.25) { l in
            Ciclo(5.2, quieta: 0) { t in
                Canvas { ctx, size in
                    let ola = sin(t * 2 * .pi)
                    let centro = CGPoint(x: size.width * 0.52 + (1 - l) * size.width * 0.7,
                                         y: size.height * 0.5 - (1 - l) * size.height * 0.5 + ola * 5)
                    luz(ctx, centro: centro, radio: size.width * 0.55, color: Paleta.dorado.opacity(0.28 * l))
                    dibujarPaloma(ctx, centro: centro, ancho: size.width * 0.82, grados: -6 + ola * 3 + (1 - l) * 18, alpha: l)
                }
            }
            }
            .frame(width: 150, height: 96)
            .padding(.top, 8).padding(.trailing, 6)
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 0) {
                Text(demo ? "CELAYA REPORTA · DEMOSTRACIÓN" : "CELAYA REPORTA").estilo(.labelMedium).foregroundStyle(Paleta.doradoSuave)
                Spacer().frame(height: 70)
                Text("¿Viste algo que hay que arreglar?").estilo(.displaySmall).foregroundStyle(.white)
                    .fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
                Text("Una foto basta. Nosotros lo mandamos al área correcta.").estilo(.bodyLarge).foregroundStyle(.white.opacity(0.86)).padding(.top, 8)
                BotonPrincipal("Reportar con foto", icono: "camera.fill", colorFondo: .white, colorTexto: Paleta.guinda700, destacado: true, accion: alReportar)
                    .objetivoGuia("reportar")
                    .padding(.top, 20)
                Button(action: alTexto) {
                    HStack(spacing: 10) {
                        Image(systemName: "keyboard").font(.system(size: 18, weight: .semibold))
                        Text("Escribir o dictar").estilo(.labelLarge)
                    }
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity, minHeight: acc.toque + 4)
                    .vidrio(RoundedRectangle(cornerRadius: 18, style: .continuous), tinte: .white.opacity(0.08), interactivo: true, claro: true)
                }
                .buttonStyle(EstiloPresionable())
                .objetivoGuia("texto")
                .padding(.top, 10)
            }
            .padding(22)
        }
        .background(FondoGuinda())
        .clipShape(RoundedRectangle(cornerRadius: 32, style: .continuous))
        .sombraCalida(6)
    }
}

private struct AvisoPendientes: View {
    let r: ResumenInicio
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Tarjeta(alPulsar: accion) {
            HStack(spacing: 12) {
                Ciclo(1.6) { p in
                    ZStack {
                        Circle().fill(Paleta.dorado.opacity((1 - p) * 0.35)).frame(width: 36 + p * 10, height: 36 + p * 10)
                        Image(systemName: "icloud.slash.fill").font(.system(size: 16)).foregroundStyle(tema.secundario)
                            .frame(width: 36, height: 36).background(Circle().fill(tema.contenedorSecundario))
                    }
                    .frame(width: 46, height: 46)
                }
                Text(r.listos > 0 ? "Tienes \(r.listos) \(r.listos == 1 ? "reporte listo" : "reportes listos") para revisar y enviar"
                                  : "\(r.sinSenal) \(r.sinSenal == 1 ? "reporte espera" : "reportes esperan") señal")
                    .estilo(.titleSmall).foregroundStyle(tema.sobreSuperficie)
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").foregroundStyle(tema.sobreVariante)
            }
        }
    }
}

/// Resumen de "Mis reportes" con números que ruedan al entrar.
private struct TusReportes: View {
    let r: ResumenInicio
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Tarjeta(alPulsar: accion) {
            HStack {
                Text("Mis reportes").estilo(.titleLarge).foregroundStyle(tema.sobreSuperficie)
                Spacer()
                Text("Ver todos").estilo(.labelLarge).foregroundStyle(tema.primario)
                Image(systemName: "chevron.right").font(.system(size: 13, weight: .bold)).foregroundStyle(tema.primario)
            }
            if r.abiertos + r.resueltos + r.sinSenal + r.listos == 0 {
                Text("Aún no has reportado nada. Tu primer reporte aparecerá aquí.").estilo(.bodyMedium).foregroundStyle(tema.sobreVariante).padding(.top, 6)
            } else {
                HStack(spacing: 0) {
                    Contador(n: r.abiertos, etiqueta: "En curso", color: Paleta.dorado)
                    Divisor()
                    Contador(n: r.resueltos, etiqueta: "Resueltos", color: Paleta.olivo)
                    Divisor()
                    Contador(n: r.sinSenal + r.listos, etiqueta: "Por enviar", color: Paleta.pizarra)
                }
                .padding(.top, 14)
            }
        }
    }

    private struct Contador: View {
        let n: Int
        let etiqueta: String
        let color: Color
        @Environment(\.tema) private var tema
        var body: some View {
            VStack(spacing: 2) {
                NumeroAnimado(valor: n, estilo: .displaySmall)
                HStack(spacing: 6) {
                    Circle().fill(color).frame(width: 8, height: 8)
                    Text(etiqueta).estilo(.labelMedium).foregroundStyle(tema.sobreVariante)
                }
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .combine)
        }
    }

    private struct Divisor: View {
        @Environment(\.tema) private var tema
        var body: some View { Rectangle().fill(tema.contornoSuave).frame(width: 1, height: 52) }
    }
}

/// Mosaico con las calles reales del centro y un "radar" en el pin.
private struct MosaicoCerca: View {
    let accion: () -> Void
    @Environment(\.tema) private var tema

    var body: some View {
        Mosaico(accion: accion) {
            ZStack(alignment: .bottomLeading) {
                tema.superficie.opacity(0.35)
                CapaCiudad(revelar: false, color: tema.primario.opacity(0.18), centroY: 0.38)
                Ciclo(2.0) { p in
                    ZStack {
                        ForEach(0..<2, id: \.self) { k in
                            let f = (p + Double(k) * 0.5).truncatingRemainder(dividingBy: 1)
                            Circle().fill(Paleta.guinda500.opacity((1 - f) * 0.4)).frame(width: 46 * f, height: 46 * f)
                        }
                        Image(systemName: "mappin").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
                            .frame(width: 32, height: 32).background(Circle().fill(Paleta.guinda700))
                    }
                    .frame(width: 46, height: 46)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
                .padding(14)
                VStack(alignment: .leading, spacing: 1) {
                    Text("Cerca de ti").estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text("Lo que reportaron tus vecinos").estilo(.bodySmall).foregroundStyle(tema.sobreVariante)
                }
                .padding(16)
            }
            .vidrio(RoundedRectangle(cornerRadius: 26, style: .continuous))
        }
    }
}

private struct MosaicoEmergencias: View {
    let accion: () -> Void

    var body: some View {
        Mosaico(accion: accion) {
            ZStack(alignment: .bottomLeading) {
                LinearGradient(colors: [Color(hex: 0xC8352C), Paleta.rojo, Color(hex: 0x7E1A15)], startPoint: .topLeading, endPoint: .bottomTrailing)
                Canvas { ctx, size in luz(ctx, centro: CGPoint(x: size.width, y: 0), radio: max(size.width, size.height) * 0.8, color: Color(hex: 0xFFB199).opacity(0.35)) }
                CapaGrano(color: .white, opacidad: 0.06)
                // Línea de pulso (electrocardiograma) que recorre el mosaico.
                Ciclo(1.4) { p in
                    Canvas { ctx, size in
                        let y = size.height * 0.36
                        let w = size.width
                        let puntos = [CGPoint(x: 0, y: y), CGPoint(x: w * 0.32, y: y), CGPoint(x: w * 0.4, y: y - 22), CGPoint(x: w * 0.48, y: y + 18),
                                      CGPoint(x: w * 0.55, y: y - 8), CGPoint(x: w * 0.6, y: y), CGPoint(x: w, y: y)]
                        var linea = Path()
                        linea.addLines(puntos)
                        ctx.stroke(linea, with: .color(.white.opacity(0.22)), style: StrokeStyle(lineWidth: 2, lineJoin: .round))
                        let x = w * p
                        let i = max(1, puntos.firstIndex { $0.x >= x } ?? puntos.count - 1)
                        let a = puntos[i - 1]
                        let b = puntos[i]
                        let punto = CGPoint(x: x, y: a.y + (b.y - a.y) * ((x - a.x) / max(b.x - a.x, 1)))
                        ctx.fill(Path(ellipseIn: CGRect(x: punto.x - 12, y: punto.y - 12, width: 24, height: 24)), with: .color(.white.opacity(0.18)))
                        ctx.fill(Path(ellipseIn: CGRect(x: punto.x - 3.5, y: punto.y - 3.5, width: 7, height: 7)), with: .color(.white.opacity(0.95)))
                    }
                }
                Image(systemName: "phone.fill").font(.system(size: 16)).foregroundStyle(.white)
                    .frame(width: 36, height: 36).background(Circle().fill(.white.opacity(0.18)))
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading).padding(14)
                VStack(alignment: .leading, spacing: 1) {
                    Text("Agua, luz y emergencias").estilo(.titleMedium).foregroundStyle(.white)
                    Text("JUMAPA · CFE · 911").estilo(.bodySmall).foregroundStyle(.white.opacity(0.85))
                }
                .padding(16)
            }
            .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        }
    }
}

private struct Mosaico<Contenido: View>: View {
    let accion: () -> Void
    @ViewBuilder var contenido: () -> Contenido
    @Environment(\.acc) private var acc

    var body: some View {
        Button(action: accion) {
            contenido()
                .frame(maxWidth: .infinity)
                .frame(height: acc.modoFacil ? 196 : 168)
                .contentShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                .sombraCalida()
        }
        .buttonStyle(EstiloPresionable(escala: 0.96))
    }
}
