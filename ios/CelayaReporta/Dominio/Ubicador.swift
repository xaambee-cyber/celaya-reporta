import CoreLocation
import Foundation

/// Ubicación actual con un tiempo máximo (no deja al vecino esperando para siempre).
///
/// Lecciones del primer iPhone real (27-nov):
///  - `requestLocation()` falla en seco con "ubicación desconocida" mientras el GPS todavía
///    calienta (sobre todo dentro de casa). Antes eso se tomaba como "no hay ubicación" y la
///    pantalla se quedaba en "Buscando tu ubicación…". Ahora ese error NO corta: se siguen
///    escuchando lecturas y se entrega la primera buena (≤ 65 m) o, al vencer el tiempo, la mejor.
///  - Solo un permiso negado corta de inmediato.
@MainActor
final class Ubicador: NSObject, CLLocationManagerDelegate {
    private let gestor = CLLocationManager()
    /// En capturas automáticas: siempre este punto y nunca se piden permisos.
    var fijo: Punto?
    private var esperando: [CheckedContinuation<Punto?, Never>] = []
    private var pidiendoPermiso: [CheckedContinuation<Void, Never>] = []
    private var mejor: CLLocation?
    private var limite: Task<Void, Never>?

    /// Precisión suficiente para poner calle y entre calles.
    static let suficiente: CLLocationAccuracy = 65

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

    private func punto(_ l: CLLocation) -> Punto {
        Punto(lat: l.coordinate.latitude, lng: l.coordinate.longitude, precisionM: l.horizontalAccuracy)
    }

    func actual(timeout: Double = 15) async -> Punto? {
        if let fijo { return fijo }
        await pedirPermiso()
        guard permitido else { return nil }
        if let l = gestor.location, Date().timeIntervalSince(l.timestamp) < 60, l.horizontalAccuracy >= 0, l.horizontalAccuracy <= Self.suficiente {
            return punto(l)
        }
        return await withCheckedContinuation { k in
            esperando.append(k)
            // Una sola búsqueda a la vez: quien llegue después espera la misma.
            guard esperando.count == 1 else { return }
            mejor = nil
            gestor.startUpdatingLocation()
            limite?.cancel()
            limite = Task { [weak self] in
                try? await Task.sleep(nanoseconds: UInt64(timeout * 1_000_000_000))
                guard !Task.isCancelled, let self else { return }
                self.terminar(con: self.mejor ?? self.gestor.location)
            }
        }
    }

    private func terminar(con l: CLLocation?) {
        gestor.stopUpdatingLocation()
        limite?.cancel()
        limite = nil
        let p = l.map(punto)
        let lista = esperando
        esperando = []
        lista.forEach { $0.resume(returning: p) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        Task { @MainActor in
            guard !self.esperando.isEmpty else { return }
            for l in locations where l.horizontalAccuracy >= 0 {
                if self.mejor == nil || l.horizontalAccuracy < self.mejor!.horizontalAccuracy { self.mejor = l }
            }
            if let m = self.mejor, m.horizontalAccuracy <= Self.suficiente { self.terminar(con: m) }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        // "Ubicación desconocida" es pasajero (el GPS sigue buscando): solo un permiso negado corta.
        let negado = (error as? CLError)?.code == .denied
        Task { @MainActor in
            if negado { self.terminar(con: nil) }
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            guard manager.authorizationStatus != .notDetermined else { return }
            let lista = self.pidiendoPermiso
            self.pidiendoPermiso = []
            lista.forEach { $0.resume() }
            if self.negado && !self.esperando.isEmpty { self.terminar(con: nil) }
        }
    }
}
