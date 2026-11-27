import CryptoKit
import Foundation
import Security

/// Identidad del teléfono: una llave P-256 que vive en el Secure Enclave (el chip de
/// seguridad del iPhone) y NUNCA sale de ahí. Cada solicitud se firma. El texto canónico es
/// idéntico al del puente (src/seguridad/firma.ts) y al de Android (datos/red/Firmador.kt).
protocol Firmador {
    /// Llave pública en formato SPKI (DER) codificada en base64.
    var llavePublica: String { get }
    /// Firma ECDSA P-256 con SHA-256, en DER y base64 (lo mismo que SHA256withECDSA en Android).
    func firmar(_ datos: Data) throws -> String
}

enum Canonico {
    static func texto(metodo: String, ruta: String, fecha: String, cuerpo: String) -> String {
        "\(metodo.uppercased())\n\(ruta)\n\(fecha)\n\(sha256Hex(Data(cuerpo.utf8)))"
    }

    static func sha256Hex(_ d: Data) -> String {
        SHA256.hash(data: d).map { String(format: "%02x", $0) }.joined()
    }
}

/// Guarda bytes en el Llavero, solo en este teléfono y solo con el equipo desbloqueado una vez.
enum Llavero {
    static func leer(_ cuenta: String) -> Data? {
        let q: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "mx.celayareporta.app",
            kSecAttrAccount as String: cuenta,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne,
        ]
        var r: CFTypeRef?
        return SecItemCopyMatching(q as CFDictionary, &r) == errSecSuccess ? r as? Data : nil
    }

    @discardableResult
    static func guardar(_ datos: Data, _ cuenta: String) -> Bool {
        borrar(cuenta)
        let q: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "mx.celayareporta.app",
            kSecAttrAccount as String: cuenta,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            kSecValueData as String: datos,
        ]
        return SecItemAdd(q as CFDictionary, nil) == errSecSuccess
    }

    static func borrar(_ cuenta: String) {
        let q: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: "mx.celayareporta.app",
            kSecAttrAccount as String: cuenta,
        ]
        SecItemDelete(q as CFDictionary)
    }
}

/// Secure Enclave si el teléfono lo tiene (todos los iPhone recientes); si no (simulador),
/// una llave P-256 normal guardada en el Llavero.
final class FirmadorSeguro: Firmador {
    private enum Llave {
        case enclave(SecureEnclave.P256.Signing.PrivateKey)
        case software(P256.Signing.PrivateKey)
    }

    private let llave: Llave
    private static let cuenta = "llave_dispositivo"

    init() {
        if SecureEnclave.isAvailable {
            if let d = Llavero.leer(Self.cuenta + "_se"), let k = try? SecureEnclave.P256.Signing.PrivateKey(dataRepresentation: d) {
                llave = .enclave(k)
                return
            }
            if let k = try? SecureEnclave.P256.Signing.PrivateKey() {
                Llavero.guardar(k.dataRepresentation, Self.cuenta + "_se")
                llave = .enclave(k)
                return
            }
        }
        if let d = Llavero.leer(Self.cuenta), let k = try? P256.Signing.PrivateKey(rawRepresentation: d) {
            llave = .software(k)
        } else {
            let k = P256.Signing.PrivateKey()
            Llavero.guardar(k.rawRepresentation, Self.cuenta)
            llave = .software(k)
        }
    }

    var llavePublica: String {
        switch llave {
        case .enclave(let k): k.publicKey.derRepresentation.base64EncodedString()
        case .software(let k): k.publicKey.derRepresentation.base64EncodedString()
        }
    }

    func firmar(_ datos: Data) throws -> String {
        switch llave {
        case .enclave(let k): try k.signature(for: datos).derRepresentation.base64EncodedString()
        case .software(let k): try k.signature(for: datos).derRepresentation.base64EncodedString()
        }
    }

    /// "Borrar mis datos": el teléfono estrena identidad la próxima vez.
    static func olvidar() {
        Llavero.borrar(cuenta)
        Llavero.borrar(cuenta + "_se")
    }
}

/// Para pruebas: llave en memoria.
final class FirmadorMemoria: Firmador {
    let k = P256.Signing.PrivateKey()
    var llavePublica: String { k.publicKey.derRepresentation.base64EncodedString() }
    func firmar(_ datos: Data) throws -> String { try k.signature(for: datos).derRepresentation.base64EncodedString() }
}

/// Datos de contacto cifrados en el teléfono (AES-256-GCM, llave en el Llavero).
enum CifradoLocal {
    private static let cuenta = "llave_contacto"

    private static func llave() -> SymmetricKey {
        if let d = Llavero.leer(cuenta) { return SymmetricKey(data: d) }
        let k = SymmetricKey(size: .bits256)
        Llavero.guardar(k.withUnsafeBytes { Data($0) }, cuenta)
        return k
    }

    static func cifrar(_ texto: String) -> String? {
        guard let caja = try? AES.GCM.seal(Data(texto.utf8), using: llave()), let todo = caja.combined else { return nil }
        return todo.base64EncodedString()
    }

    static func descifrar(_ b64: String) -> String? {
        guard let d = Data(base64Encoded: b64), let caja = try? AES.GCM.SealedBox(combined: d),
              let claro = try? AES.GCM.open(caja, using: llave()) else { return nil }
        return String(data: claro, encoding: .utf8)
    }

    static func olvidar() { Llavero.borrar(cuenta) }
}
