import SwiftUI
import UIKit
import UserNotifications

/// Avisos: mostrarlos aunque la app esté abierta y abrir el reporte al tocarlos.
final class Delegado: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        SegundoPlano.registrar { Contenedor.compartido }
        return true
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list]
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let info = response.notification.request.content.userInfo
        let reporte = info["reporteId"] as? String
        let pendiente = info["pendienteId"] as? String
        await MainActor.run {
            if let reporte { Contenedor.compartido.destino = "reporte/\(reporte)" }
            else if let pendiente { Contenedor.compartido.destino = "pendiente/\(pendiente)" }
        }
    }
}

@main
struct CelayaReportaApp: App {
    @UIApplicationDelegateAdaptor(Delegado.self) private var delegado
    @State private var c = Contenedor.compartido
    @Environment(\.scenePhase) private var fase

    var body: some Scene {
        WindowGroup {
            Raiz(c: c)
        }
        .onChange(of: fase) { _, nueva in
            switch nueva {
            case .active:
                Task {
                    await SegundoPlano.analizarPendientes(c)
                    await SegundoPlano.sincronizar(c)
                }
            case .background:
                SegundoPlano.programar()
            default:
                break
            }
        }
    }
}
