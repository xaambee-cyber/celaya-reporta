import SwiftUI

/// Campo de texto de vidrio con etiqueta, varias líneas opcionales y botón de dictado.
struct CampoTexto: View {
    let etiqueta: String?
    @Binding var texto: String
    var pista = ""
    var lineas: ClosedRange<Int> = 1...1
    var teclado: UIKeyboardType = .default
    var conDictado = false
    var icono: String?
    @State private var dictando = false
    @FocusState private var enfocado: Bool
    @Environment(\.tema) private var tema
    @Environment(\.acc) private var acc

    init(_ etiqueta: String?, texto: Binding<String>, pista: String = "", lineas: ClosedRange<Int> = 1...1,
         teclado: UIKeyboardType = .default, conDictado: Bool = false, icono: String? = nil) {
        self.etiqueta = etiqueta; _texto = texto; self.pista = pista; self.lineas = lineas
        self.teclado = teclado; self.conDictado = conDictado; self.icono = icono
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if let etiqueta { Text(etiqueta).estilo(.labelMedium).foregroundStyle(tema.sobreVariante) }
            HStack(alignment: lineas.upperBound > 1 ? .top : .center, spacing: 10) {
                if let icono { Image(systemName: icono).foregroundStyle(tema.sobreVariante) }
                TextField(pista, text: $texto, axis: lineas.upperBound > 1 ? .vertical : .horizontal)
                    .lineLimit(lineas)
                    .keyboardType(teclado)
                    .estilo(.bodyLarge)
                    .foregroundStyle(tema.sobreSuperficie)
                    .focused($enfocado)
                    .textInputAutocapitalization(teclado == .emailAddress ? .never : .sentences)
                if conDictado {
                    Button { dictando = true } label: {
                        Image(systemName: "mic.fill").font(.system(size: 17, weight: .semibold)).foregroundStyle(tema.primario)
                            .frame(width: 40, height: 40).vidrio(Circle(), interactivo: true)
                    }
                    .accessibilityLabel("Dictar con la voz")
                }
            }
            .padding(.horizontal, 14).padding(.vertical, 10)
            .frame(minHeight: acc.toque + 4)
            .vidrio(RoundedRectangle(cornerRadius: 16, style: .continuous), tinte: tema.superficie.opacity(acc.oscuro ? 0.2 : 0.5))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(enfocado ? tema.primario : .clear, lineWidth: 2))
            .animation(.easeOut(duration: 0.2), value: enfocado)
        }
        .sheet(isPresented: $dictando) {
            HojaDictado { dicho in texto = (texto + " " + dicho).trimmingCharacters(in: .whitespaces) }
        }
    }
}
