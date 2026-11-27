import SwiftUI

struct AjustesView: View {
    @Bindable var c: Contenedor
    let alVerGuia: () -> Void
    @State private var confirmarBorrado = false
    @State private var editarContacto = false
    @State private var contacto = Contacto()
    @State private var url = ""
    @Environment(\.tema) private var tema
    @Environment(\.openURL) private var abrirURL

    private var prefs: Preferencias { c.prefs }

    private func enlace(_ k: WritableKeyPath<Ajustes, Bool>) -> Binding<Bool> {
        Binding(get: { prefs.ajustes[keyPath: k] }, set: { v in prefs.cambiar { $0[keyPath: k] = v } })
    }

    var body: some View {
        FondoCelaya(.suave) {
            ScrollView {
                VStack(spacing: 14) {
                    TituloSeccion("Accesibilidad")
                    Tarjeta {
                        Interruptor(icono: "textformat.size", titulo: "Modo fácil", sub: "Letra y botones más grandes", valor: enlace(\.modoFacil))
                        Interruptor(icono: "speaker.wave.2.fill", titulo: "Leer en voz alta", sub: "La app lee los avisos y el estado de tus reportes", valor: enlace(\.leerEnVoz))
                        Interruptor(icono: "circle.lefthalf.filled", titulo: "Alto contraste", sub: "Colores más fuertes y bordes marcados", valor: enlace(\.altoContraste))
                        Interruptor(icono: "figure.walk.motion", titulo: "Reducir movimiento", sub: "Sin animaciones", valor: enlace(\.reducirMovimiento))
                        Text("Tema").estilo(.titleMedium).foregroundStyle(tema.sobreSuperficie).padding(.top, 8)
                        Picker("Tema", selection: Binding(get: { prefs.ajustes.tema }, set: { v in prefs.cambiar { $0.tema = v } })) {
                            Text("Como el teléfono").tag("sistema")
                            Text("Claro").tag("claro")
                            Text("Oscuro").tag("oscuro")
                        }
                        .pickerStyle(.segmented)
                        .padding(.top, 6)
                        Text("También funciona con VoiceOver y respeta el tamaño de letra de tu iPhone.").estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 8)
                    }

                    TituloSeccion("Mis datos de contacto")
                    Tarjeta {
                        Text(contacto.vacio ? "No has guardado datos. Son opcionales." : [contacto.nombre, contacto.telefono, contacto.correo].compactMap { $0 }.filter { !$0.isEmpty }.joined(separator: " · "))
                            .estilo(.bodyLarge).foregroundStyle(tema.sobreSuperficie)
                        Text("Se guardan cifrados en tu teléfono y solo se envían al municipio si tú lo eliges en cada reporte.")
                            .estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.vertical, 6)
                        FilaAccion(contacto.vacio ? "Agregar mis datos" : "Editar mis datos", icono: "person.fill") { editarContacto = true }
                    }

                    TituloSeccion("Ayuda y privacidad")
                    Tarjeta(relleno: 6) {
                        FilaAccion("Ver la guía otra vez", subtitulo: "Te señalamos cada botón", icono: "questionmark.circle", accion: alVerGuia)
                        FilaAccion("Aviso de privacidad", icono: "hand.raised.fill") {
                            let base = prefs.ajustes.servidorUrl.trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
                            if let u = URL(string: (base.isEmpty ? "https://reporta.ejemplo.mx" : base) + "/privacidad") { abrirURL(u) }
                        }
                        FilaAccion("Borrar mis datos", subtitulo: "Desvincula este teléfono de tus reportes", icono: "trash.fill", colorIcono: tema.error) { confirmarBorrado = true }
                    }

                    TituloSeccion("Pruebas")
                    Tarjeta {
                        Interruptor(icono: "testtube.2", titulo: "Modo demostración", sub: "Funciona sin servidor, con datos de ejemplo", valor: enlace(\.modoDemo))
                        CampoTexto("Servidor (ej. http://192.168.1.50:8080)", texto: $url, pista: "Vacío = demostración", teclado: .URL)
                            .padding(.top, 8)
                        BotonSecundario("Guardar servidor", icono: "checkmark") {
                            let limpio = url.trimmingCharacters(in: .whitespaces)
                            prefs.cambiar { $0.servidorUrl = limpio }
                        }
                        .padding(.top, 8)
                        Text(c.modoDemo ? "Ahora: modo demostración (sin servidor)." : "Ahora: conectado a \(prefs.ajustes.servidorUrl)")
                            .estilo(.bodySmall).foregroundStyle(tema.sobreVariante).padding(.top, 6)
                    }

                    Text("Celaya Reporta \(Contenedor.versionApp) · Hackathon Celaya Innova 2026.\nMapas de Apple. Calles del fondo © colaboradores de OpenStreetMap (ODbL). Tipografía Montserrat (OFL).")
                        .estilo(.bodySmall).foregroundStyle(tema.sobreVariante).frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 12)
                }
                .padding(.horizontal, 16)
            }
        }
        .navigationTitle("Ajustes")
        .navigationBarTitleDisplayMode(.large)
        .onAppear {
            contacto = c.contacto()
            url = prefs.ajustes.servidorUrl
        }
        .alert("¿Borrar tus datos?", isPresented: $confirmarBorrado) {
            Button("Borrar", role: .destructive) {
                Task {
                    await c.borrarMisDatos()
                    contacto = Contacto()
                }
            }
            Button("Cancelar", role: .cancel) {}
        } message: {
            Text("Se borran tus datos de contacto, tus fotos y la lista de tus reportes en este teléfono y en nuestro servidor. Los reportes ya registrados en el municipio siguen allá. No se puede deshacer.")
        }
        .sheet(isPresented: $editarContacto) {
            EditarContacto(inicial: contacto) { nuevo in
                c.guardarContacto(nuevo)
                contacto = c.contacto()
            }
        }
    }
}

private struct EditarContacto: View {
    let inicial: Contacto
    let alGuardar: (Contacto) -> Void
    @State private var nombre = ""
    @State private var telefono = ""
    @State private var correo = ""
    @State private var domicilio = ""
    @Environment(\.dismiss) private var cerrar

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    CampoTexto("Nombre", texto: $nombre)
                    CampoTexto("Teléfono", texto: $telefono, teclado: .phonePad)
                    CampoTexto("Correo", texto: $correo, teclado: .emailAddress)
                    CampoTexto("Domicilio", texto: $domicilio)
                }
                .padding(20)
            }
            .background(FondoSuave())
            .navigationTitle("Mis datos de contacto")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancelar") { cerrar() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Guardar") {
                        alGuardar(Contacto(nombre: String(nombre.prefix(120)), domicilio: String(domicilio.prefix(200)),
                                           telefono: String(telefono.prefix(20)), correo: String(correo.prefix(120))))
                        cerrar()
                    }
                    .fontWeight(.bold)
                }
            }
        }
        .onAppear {
            nombre = inicial.nombre ?? ""
            telefono = inicial.telefono ?? ""
            correo = inicial.correo ?? ""
            domicilio = inicial.domicilio ?? ""
        }
    }
}
