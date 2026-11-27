import SwiftUI
import UIKit

private func vibrar() { UIImpactFeedbackGenerator(style: .medium).impactOccurred() }

/// Botón principal: vidrio guinda (Liquid Glass en iOS 26), grande, con resorte y vibración.
struct BotonPrincipal: View {
    let texto: String
    var icono: String?
    var habilitado = true
    var cargando = false
    var colorFondo: Color?
    var colorTexto: Color?
    var destacado = false
    let accion: () -> Void
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    init(_ texto: String, icono: String? = nil, habilitado: Bool = true, cargando: Bool = false, colorFondo: Color? = nil,
         colorTexto: Color? = nil, destacado: Bool = false, accion: @escaping () -> Void) {
        self.texto = texto; self.icono = icono; self.habilitado = habilitado; self.cargando = cargando
        self.colorFondo = colorFondo; self.colorTexto = colorTexto; self.destacado = destacado; self.accion = accion
    }

    var body: some View {
        let activo = habilitado && !cargando
        let fondo = activo ? (colorFondo ?? tema.primario) : tema.variante
        let frente = activo ? (colorTexto ?? tema.sobrePrimario) : tema.sobreVariante
        let forma = RoundedRectangle(cornerRadius: 20, style: .continuous)
        Button {
            vibrar()
            accion()
        } label: {
            HStack(spacing: 10) {
                if cargando {
                    ProgressView().tint(frente)
                } else if let icono {
                    Image(systemName: icono).font(.system(size: acc.modoFacil ? 24 : 20, weight: .semibold))
                }
                Text(texto).estilo(.labelLarge).multilineTextAlignment(.center)
            }
            .foregroundStyle(frente)
            .padding(.horizontal, 20)
            .padding(.vertical, 14)
            .frame(maxWidth: .infinity, minHeight: acc.botonAlto)
            .background(fondoBoton(fondo, activo: activo, forma: forma))
            .overlay { if acc.altoContraste { forma.stroke(tema.sobreSuperficie, lineWidth: 2) } }
            .clipShape(forma)
            .modifier(SiBrillo(activo: destacado && activo))
            .contentShape(forma)
        }
        .buttonStyle(EstiloPresionable(escala: 0.96))
        .disabled(!activo)
    }

    @ViewBuilder
    private func fondoBoton(_ color: Color, activo: Bool, forma: RoundedRectangle) -> some View {
        if activo && !acc.altoContraste {
            if #available(iOS 26.0, *) {
                // Vidrio teñido: el color de la marca con la refracción de iOS 26.
                forma.fill(color.opacity(0.82)).glassEffect(.regular.tint(color).interactive(), in: forma)
            } else {
                forma.fill(color)
            }
        } else {
            forma.fill(color)
        }
    }
}

private struct SiBrillo: ViewModifier {
    let activo: Bool
    func body(content: Content) -> some View {
        if activo { content.brillo(intensidad: 0.22, duracion: 1.3, pausa: 2.6) } else { content }
    }
}

/// Botón secundario: vidrio claro con texto guinda.
struct BotonSecundario: View {
    let texto: String
    var icono: String?
    var habilitado = true
    let accion: () -> Void
    @Environment(\.acc) private var acc
    @Environment(\.tema) private var tema

    init(_ texto: String, icono: String? = nil, habilitado: Bool = true, accion: @escaping () -> Void) {
        self.texto = texto; self.icono = icono; self.habilitado = habilitado; self.accion = accion
    }

    var body: some View {
        let forma = RoundedRectangle(cornerRadius: 18, style: .continuous)
        Button(action: accion) {
            HStack(spacing: 8) {
                if let icono { Image(systemName: icono).font(.system(size: 18, weight: .semibold)) }
                Text(texto).estilo(.labelLarge).multilineTextAlignment(.center)
            }
            .foregroundStyle(habilitado ? tema.primario : tema.contorno)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: acc.toque + 4)
            .vidrio(forma, interactivo: true)
            .overlay(forma.stroke(tema.primario.opacity(acc.altoContraste ? 1 : 0.35), lineWidth: acc.altoContraste ? 2 : 1))
            .contentShape(forma)
        }
        .buttonStyle(EstiloPresionable(escala: 0.97))
        .disabled(!habilitado)
    }
}

/// Tarjeta de vidrio esmerilado. Si tiene acción, rebota al tocarla.
struct Tarjeta<Contenido: View>: View {
    var relleno: CGFloat = 18
    var alPulsar: (() -> Void)?
    @ViewBuilder var contenido: () -> Contenido
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    init(relleno: CGFloat = 18, alPulsar: (() -> Void)? = nil, @ViewBuilder contenido: @escaping () -> Contenido) {
        self.relleno = relleno; self.alPulsar = alPulsar; self.contenido = contenido
    }

    var body: some View {
        let forma = RoundedRectangle(cornerRadius: 24, style: .continuous)
        let cuerpo = VStack(alignment: .leading, spacing: 0, content: contenido)
            .padding(relleno)
            .frame(maxWidth: .infinity, alignment: .leading)
            .vidrio(forma, tinte: tema.superficie.opacity(acc.oscuro ? 0.25 : 0.45), interactivo: alPulsar != nil)
            .sombraCalida()
        if let alPulsar {
            Button(action: alPulsar) { cuerpo.contentShape(forma) }
                .buttonStyle(EstiloPresionable())
        } else {
            cuerpo
        }
    }
}

extension View {
    /// Sombra corta y cálida (guinda) que separa del fondo con trama.
    @ViewBuilder
    func sombraCalida(_ alto: CGFloat = 3) -> some View {
        modifier(SombraCalida(alto: alto))
    }
}

private struct SombraCalida: ViewModifier {
    let alto: CGFloat
    @Environment(\.acc) private var acc
    func body(content: Content) -> some View {
        if acc.altoContraste || acc.oscuro {
            content
        } else {
            content.shadow(color: Paleta.guinda700.opacity(0.13), radius: alto * 2, x: 0, y: alto)
        }
    }
}

/// Texto chico en mayúsculas para rotular secciones ("QUÉ", "DÓNDE"…).
struct Rotulo: View {
    let texto: String
    var color: Color?
    @Environment(\.tema) private var tema
    init(_ texto: String, color: Color? = nil) { self.texto = texto; self.color = color }
    var body: some View {
        Text(texto.uppercased()).estilo(.labelSmall).foregroundStyle(color ?? tema.sobreVariante)
            .accessibilityAddTraits(.isHeader)
    }
}

/// Estatus con un punto que late mientras el reporte sigue vivo.
struct ChipEstatus: View {
    let texto: String
    let estatus: Int?
    var estado = ""
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    var body: some View {
        let fondo = ColoresEstatus.fondo(estatus, estado: estado, tema: tema, oscuro: acc.oscuro)
        let frente = ColoresEstatus.texto(estatus, estado: estado, tema: tema, oscuro: acc.oscuro)
        let vivo = estado != "fallido" && (estatus == 1 || estatus == 2)
        HStack(spacing: 6) {
            Ciclo(1.8) { p in
                Canvas { ctx, size in
                    let r = size.width / 2
                    let c = CGPoint(x: r, y: r)
                    if vivo {
                        let rr = r * (0.6 + p * 1.1)
                        ctx.fill(Path(ellipseIn: CGRect(x: c.x - rr, y: c.y - rr, width: rr * 2, height: rr * 2)), with: .color(frente.opacity((1 - p) * 0.45)))
                    }
                    ctx.fill(Path(ellipseIn: CGRect(x: c.x - r * 0.6, y: c.y - r * 0.6, width: r * 1.2, height: r * 1.2)), with: .color(frente))
                }
                .frame(width: 10, height: 10)
            }
            Text(texto).estilo(.labelMedium).foregroundStyle(frente)
        }
        .padding(.leading, 10).padding(.trailing, 12).padding(.vertical, 5)
        .background(Capsule().fill(fondo))
        .animation(.easeInOut(duration: 0.4), value: estatus)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Estado: \(texto)")
    }
}

enum TipoAviso { case info, alerta, error, exito }

struct Aviso<Accion: View>: View {
    let texto: String
    var tipo: TipoAviso = .info
    var titulo: String?
    @ViewBuilder var accion: () -> Accion
    @Environment(\.tema) private var tema

    init(_ texto: String, tipo: TipoAviso = .info, titulo: String? = nil, @ViewBuilder accion: @escaping () -> Accion) {
        self.texto = texto; self.tipo = tipo; self.titulo = titulo; self.accion = accion
    }

    var body: some View {
        let (fondo, frente, icono): (Color, Color, String) = {
            switch tipo {
            case .info: return (tema.contenedorSecundario, tema.sobreContenedorSecundario, "info.circle.fill")
            case .alerta: return (tema.contenedorSecundario, tema.sobreContenedorSecundario, "exclamationmark.triangle.fill")
            case .error: return (tema.contenedorError, tema.sobreContenedorError, "exclamationmark.triangle.fill")
            case .exito: return (tema.contenedorTerciario, tema.sobreContenedorTerciario, "checkmark.circle.fill")
            }
        }()
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: icono).font(.system(size: 20)).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    if let titulo { Text(titulo).estilo(.titleSmall) }
                    Text(texto).estilo(.bodyMedium).fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }
            accion()
        }
        .foregroundStyle(frente)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(fondo))
    }
}

extension Aviso where Accion == EmptyView {
    init(_ texto: String, tipo: TipoAviso = .info, titulo: String? = nil) {
        self.init(texto, tipo: tipo, titulo: titulo) { EmptyView() }
    }
}

/// Fila de lista con ícono, título, subtítulo y flecha.
struct FilaAccion: View {
    let titulo: String
    var subtitulo: String?
    var icono: String?
    var colorIcono: Color?
    let accion: () -> Void
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    init(_ titulo: String, subtitulo: String? = nil, icono: String? = nil, colorIcono: Color? = nil, accion: @escaping () -> Void) {
        self.titulo = titulo; self.subtitulo = subtitulo; self.icono = icono; self.colorIcono = colorIcono; self.accion = accion
    }

    var body: some View {
        let c = colorIcono ?? tema.primario
        Button(action: accion) {
            HStack(spacing: 14) {
                if let icono {
                    Image(systemName: icono).foregroundStyle(c).frame(width: 42, height: 42).background(Circle().fill(c.opacity(0.12)))
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(titulo).estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    if let subtitulo { Text(subtitulo).estilo(.bodyMedium).foregroundStyle(tema.sobreVariante) }
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").foregroundStyle(tema.sobreVariante).font(.system(size: 14, weight: .semibold))
            }
            .padding(.horizontal, 12).padding(.vertical, 10)
            .frame(minHeight: acc.toque + 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(EstiloPresionable(escala: 0.98))
    }
}

/// "día 2 de ~5": se llena al aparecer, con degradado dorado.
struct BarraPlazo: View {
    let dia: Int
    let de: Int
    let fraccion: Double
    let vencido: Bool
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc
    @State private var avance: Double = 0

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Plazo estimado").estilo(.titleSmall).foregroundStyle(tema.sobreSuperficie)
                Spacer()
                Text(vencido ? "Superó el plazo de ~\(de) días" : "día \(dia) de ~\(de)")
                    .estilo(.bodySmall).foregroundStyle(vencido ? tema.error : tema.sobreVariante)
            }
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(tema.variante)
                    Capsule()
                        .fill(LinearGradient(colors: vencido ? [tema.error, tema.error] : [Paleta.dorado, Paleta.doradoTexto], startPoint: .leading, endPoint: .trailing))
                        .frame(width: max(12, geo.size.width * avance))
                        .opacity(avance > 0 ? 1 : 0)
                }
            }
            .frame(height: 12)
        }
        .accessibilityElement(children: .combine)
        .onAppear {
            if acc.reducirMovimiento { avance = fraccion } else { withAnimation(.enfatizada(1.1).delay(0.25)) { avance = fraccion } }
        }
    }
}

/// Tres tramos (Recibido · En proceso · Resuelto) que se llenan de izquierda a derecha.
struct PasosMini: View {
    let estatus: Int?
    var estado = ""
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc
    @State private var avance: Double = 0

    var body: some View {
        let e = estado == "fallido" ? 0 : (estatus ?? 0)
        let colores = e == 4 ? [Paleta.pizarra, Paleta.gris, Paleta.gris] : [Paleta.pizarra, Paleta.dorado, Paleta.olivo]
        let llenos = e == 4 ? 3 : min(max(e, 0), 3)
        GeometryReader { geo in
            let hueco: CGFloat = 5
            let w = (geo.size.width - hueco * 2) / 3
            HStack(spacing: hueco) {
                ForEach(0..<3, id: \.self) { i in
                    let f = min(max(avance - Double(i), 0), 1)
                    ZStack(alignment: .leading) {
                        Capsule().fill(tema.variante)
                        Capsule().fill(colores[i]).frame(width: max(6, w * f)).opacity(f > 0 ? 1 : 0)
                    }
                    .frame(width: w)
                }
            }
        }
        .frame(height: 6)
        .accessibilityHidden(true)
        .onAppear {
            if acc.reducirMovimiento { avance = Double(llenos) } else { withAnimation(.enfatizada(0.38 * Double(max(llenos, 1))).delay(0.2)) { avance = Double(llenos) } }
        }
    }
}

struct Cargando: View {
    let texto: String
    init(_ texto: String) { self.texto = texto }
    var body: some View { PalomaCargando(texto: texto).padding(32).frame(maxWidth: .infinity) }
}

/// Interruptor con ícono, título y explicación (accesibilidad, modo demostración).
struct Interruptor: View {
    let icono: String
    let titulo: String
    let sub: String
    @Binding var valor: Bool
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    var body: some View {
        Toggle(isOn: $valor) {
            HStack(spacing: 14) {
                Image(systemName: icono).font(.system(size: acc.modoFacil ? 26 : 22)).foregroundStyle(tema.primario).frame(width: 32)
                VStack(alignment: .leading, spacing: 1) {
                    Text(titulo).estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie)
                    Text(sub).estilo(.bodyMedium).foregroundStyle(tema.sobreVariante)
                }
            }
        }
        .tint(tema.primario)
        .padding(.vertical, 8)
    }
}

/// Pequeño encabezado de sección (Ajustes, guías).
struct TituloSeccion: View {
    let texto: String
    @Environment(\.tema) private var tema
    init(_ texto: String) { self.texto = texto }
    var body: some View {
        Text(texto).estilo(.titleMedium).foregroundStyle(tema.primario)
            .padding(.top, 6).padding(.leading, 4)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityAddTraits(.isHeader)
    }
}
