import MapKit
import SwiftUI

/// Mapa con un pin fijo al centro. Si es interactivo, el vecino mueve el mapa hasta que el pin
/// quede donde está el problema (igual que en Android). Usa los mapas de Apple: gratis, sin llave.
///
/// Cuidado con el eco: cuando la app centra el mapa, MapKit avisa "la cámara se movió" con un
/// centro casi igual (no idéntico). Si ese aviso se tratara como un movimiento del vecino, la app
/// volvería a centrar, MapKit volvería a avisar… y la pantalla se congela. Por eso solo cuenta como
/// movimiento del vecino el que se aleja más de ~3 m de lo que la app pidió.
struct MapaPin: View {
    let lat: Double
    let lng: Double
    var interactivo = false
    var zoom: Double = 400
    var alMover: ((Double, Double) -> Void)?
    @State private var posicion: MapCameraPosition = .automatic
    @State private var moviendo = false
    /// Último centro que puso la app (o que ya se le avisó). Sirve para ignorar el eco.
    @State private var centroConocido: CLLocationCoordinate2D?

    private static func distinto(_ a: CLLocationCoordinate2D, _ b: CLLocationCoordinate2D) -> Bool {
        distanciaM(a.latitude, a.longitude, b.latitude, b.longitude) > 3
    }

    var body: some View {
        Map(position: $posicion, interactionModes: interactivo ? [.pan, .zoom] : []) {
            UserAnnotation()
        }
        .mapStyle(.standard(pointsOfInterest: .excludingAll))
        .onMapCameraChange(frequency: .continuous) { ctx in
            guard interactivo else { return }
            if let c = centroConocido, !Self.distinto(c, ctx.region.center) { return }
            if !moviendo { moviendo = true }
        }
        .onMapCameraChange(frequency: .onEnd) { ctx in
            if moviendo { moviendo = false }
            guard interactivo else { return }
            let centro = ctx.region.center
            if let c = centroConocido, !Self.distinto(c, centro) { return }
            centroConocido = centro
            alMover?(centro.latitude, centro.longitude)
        }
        .overlay {
            // El pin vive fuera del mapa: siempre al centro, salta un poco al mover.
            Image(systemName: "mappin.circle.fill")
                .font(.system(size: 40))
                .symbolRenderingMode(.palette)
                .foregroundStyle(.white, Paleta.guinda700)
                .shadow(color: .black.opacity(0.25), radius: 4, y: 2)
                .offset(y: moviendo ? -26 : -18)
                .animation(.spring(response: 0.3, dampingFraction: 0.6), value: moviendo)
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
        .onAppear { centrar() }
        .onChange(of: lat) { _, _ in centrarSiCambio() }
        .onChange(of: lng) { _, _ in centrarSiCambio() }
        .accessibilityElement()
        .accessibilityLabel(interactivo ? "Mapa. Mueve el mapa para colocar el pin en el lugar del problema." : "Mapa con la ubicación del reporte")
    }

    /// Solo se recentra si el punto cambió de verdad (por ejemplo, al elegir una calle en la
    /// búsqueda), no cuando es el mismo punto que el vecino acaba de poner moviendo el mapa.
    private func centrarSiCambio() {
        let nuevo = CLLocationCoordinate2D(latitude: lat, longitude: lng)
        if let c = centroConocido, !Self.distinto(c, nuevo) { return }
        centrar()
    }

    private func centrar() {
        let c = CLLocationCoordinate2D(latitude: lat, longitude: lng)
        centroConocido = c
        posicion = .camera(MapCamera(centerCoordinate: c, distance: zoom))
    }
}
