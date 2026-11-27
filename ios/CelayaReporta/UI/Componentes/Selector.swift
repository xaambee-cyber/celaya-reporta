import SwiftUI

struct OpcionSelector: Identifiable, Hashable {
    let id: String
    let titulo: String
    var grupo: String?
    var subtitulo: String?
    var icono: String?
}

/// Lista con búsqueda en una hoja (elegir problema o colonia). La búsqueda ignora acentos.
struct SelectorLista: View {
    let titulo: String
    let opciones: [OpcionSelector]
    var pista = "Buscar"
    let alElegir: (OpcionSelector) -> Void
    @State private var q = ""
    @Environment(\.dismiss) private var cerrar
    @Environment(\.tema) private var tema

    private var filtradas: [OpcionSelector] {
        let t = q.trimmingCharacters(in: .whitespaces)
        guard !t.isEmpty else { return opciones }
        return opciones.filter {
            $0.titulo.range(of: t, options: [.caseInsensitive, .diacriticInsensitive]) != nil
                || ($0.grupo ?? "").range(of: t, options: [.caseInsensitive, .diacriticInsensitive]) != nil
        }
    }

    private var grupos: [(String, [OpcionSelector])] {
        var orden: [String] = []
        var mapa: [String: [OpcionSelector]] = [:]
        for o in filtradas {
            let g = o.grupo ?? ""
            if mapa[g] == nil { orden.append(g) }
            mapa[g, default: []].append(o)
        }
        return orden.map { ($0, mapa[$0]!) }
    }

    var body: some View {
        NavigationStack {
            List {
                ForEach(grupos, id: \.0) { g in
                    Section(g.0) {
                        ForEach(g.1) { o in
                            Button {
                                alElegir(o)
                                cerrar()
                            } label: {
                                HStack(spacing: 12) {
                                    if let icono = o.icono {
                                        Image(systemName: icono).foregroundStyle(tema.primario).frame(width: 30)
                                    }
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(o.titulo).estilo(.titleSmall).foregroundStyle(tema.sobreSuperficie)
                                        if let s = o.subtitulo { Text(s).estilo(.bodySmall).foregroundStyle(tema.sobreVariante) }
                                    }
                                }
                                .padding(.vertical, 4)
                            }
                        }
                    }
                }
                if filtradas.isEmpty {
                    Text("Sin resultados para «\(q)».").estilo(.bodyMedium).foregroundStyle(tema.sobreVariante)
                }
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
            .background(FondoSuave())
            .searchable(text: $q, placement: .navigationBarDrawer(displayMode: .always), prompt: pista)
            .navigationTitle(titulo)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cerrar") { cerrar() } }
            }
        }
    }
}
