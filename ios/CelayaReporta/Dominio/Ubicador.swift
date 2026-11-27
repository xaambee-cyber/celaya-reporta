import CoreLocation
import Foundation

/// Ubicación actual con un tiempo máximo (no deja al vecino esperando para siempre).
@MainActor
final class Ubicador: NSObject, CLLocationManagerDelegate {
    private let gestor = CLLocationManager()
    /// En capturas automáticas: siempre este punto y nunca se piden permisos.
    var fijo: Punto?
    private var esperando: [CheckedContinuation<Punto?, Never>] = []
    private var pidiendoPermiso: [CheckedContinuation<Void, Never>] = []

    override init() {
        super.init()
        gestor.delegate = self
        gestor.desiredAccuracy = kCLLocationAccuracyBest
    }

    var permitido: Bool {
        let s = gestor.authorizationStatus
        return s == .authorizedWhenInUse || s == .authorizedAlways
    }

    var negado: Bool {
        let s = gestor.authorizationStatus
        return s == .denied || s == .restricted
    }

    /// Pide permiso (si no se ha pedido) y espera la respuesta.
    func pedirPermiso() async {
        guard fijo == nil, gestor.authorizationStatus == .notDetermined else { return }
        await withCheckedContinuation { k in
            pidiendoPermiso.append(k)
            gestor.requestWhenInUseAuthorization()
        }
    }

    func actual(timeout: Double = 12) async -> Punto? {
        if let fijo { return fijo }
        await pedirPermiso()
        guard permitido else { return nil }
        if let l = gestor.location, Date().timeIntervalSince(l.timestamp) < 30, l.horizontalAccuracy < 60 {
            return Punto(lat: l.coordinate.latitude, lng: l.coordinate.longitude, precisionM: l.horizontalAccuracy)
        }
        return await withCheckedContinuation { k in
            esperando.append(k)
            gestor.requestLocation()
            DispatchQueue.main.asyncAfter(deadline: .now() + timeout) { [weak self] in
                self?.entregar(self?.gestor.location.map { Punto(lat: $0.coordinate.latitude, lng: $0.coordinate.longitude, precisionM: $0.horizontalAccuracy) })
            }
        }
    }

    private func entregar(_ p: Punto?) {
        let lista = esperando
        esperando = []
        lista.forEach { $0.resume(returning: p) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let l = locations.last else { return }
        let p = Punto(lat: l.coordinate.latitude, lng: l.coordinate.longitude, precisionM: l.horizontalAccuracy)
        Task { @MainActor in self.entregar(p) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in self.entregar(nil) }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            guard manager.authorizationStatus != .notDetermined else { return }
            let lista = self.pidiendoPermiso
            self.pidiendoPermiso = []
            lista.forEach { $0.resume() }
        }
    }
}
