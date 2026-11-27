import MapKit
import SwiftUI

/// Mapa con un pin fijo al centro. Si es interactivo, el vecino mueve el mapa hasta que el pin
/// quede donde está el problema (igual que en Android). Usa los mapas de Apple: gratis, sin llave.
struct MapaPin: View {
    let lat: Double
    let lng: Double
    var interactivo = false
    var zoom: Double = 400
    var alMover: ((Double, Double) -> Void)?
    @State private var posicion: MapCameraPosition = .automatic
    @State private var moviendo = false
    @Environment(\.tema) private var tema

    var body: some View {
        Map(position: $posicion, interactionModes: interactivo ? [.pan, .zoom] : []) {
            UserAnnotation()
        }
            .mapStyle(.standard(pointsOfInterest: .excludingAll))
            .onMapCameraChange(frequency: .continuous) { _ in if interactivo { moviendo = true } }
            .onMapCameraChange(frequency: .onEnd) { ctx in
                moviendo = false
                guard interactivo else { return }
                alMover?(ctx.region.center.latitude, ctx.region.center.longitude)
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
            .onChange(of: lat) { _, _ in if !moviendo { centrar() } }
            .onChange(of: lng) { _, _ in if !moviendo { centrar() } }
            .accessibilityElement()
            .accessibilityLabel(interactivo ? "Mapa. Mueve el mapa para colocar el pin en el lugar del problema." : "Mapa con la ubicación del reporte")
    }

    private func centrar() {
        posicion = .camera(MapCamera(centerCoordinate: CLLocationCoordinate2D(latitude: lat, longitude: lng), distance: zoom))
    }
}
