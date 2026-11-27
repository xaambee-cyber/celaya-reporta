import CoreGraphics
import SwiftUI

/// Lector mínimo de trazos SVG ("d" de un <path>): M L H V C S Q T Z, absolutos y relativos.
/// Lo necesitan el logo oficial (mismos trazos que el SVG del municipio) y el mapa del centro.
/// Acepta los números compactos de los SVG exportados ("1.4.3" = 1.4 y .3; "-.6").
enum TrazoSVG {
    static func path(_ d: String) -> CGPath {
        let p = CGMutablePath()
        var lector = Lector(Array(d.utf8))
        var actual = CGPoint.zero
        var inicio = CGPoint.zero
        var ultimoControl: CGPoint?
        var ultimoCuadratico: CGPoint?
        var comando: UInt8 = 0

        while true {
            lector.saltarSeparadores()
            guard let c = lector.ver() else { break }
            if Lector.esComando(c) {
                comando = c
                lector.avanzar()
            } else if comando == 0 {
                lector.avanzar()
                continue
            }
            let relativo = comando >= 97 // minúscula
            let base = relativo ? actual : .zero
            switch comando | 0x20 { // a minúscula
            case UInt8(ascii: "m"):
                guard let x = lector.numero(), let y = lector.numero() else { return p }
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.move(to: actual)
                inicio = actual
                // Pares siguientes tras un "M" son líneas.
                comando = relativo ? UInt8(ascii: "l") : UInt8(ascii: "L")
                ultimoControl = nil; ultimoCuadratico = nil
            case UInt8(ascii: "l"):
                guard let x = lector.numero(), let y = lector.numero() else { return p }
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.addLine(to: actual)
                ultimoControl = nil; ultimoCuadratico = nil
            case UInt8(ascii: "h"):
                guard let x = lector.numero() else { return p }
                actual = CGPoint(x: (relativo ? actual.x : 0) + x, y: actual.y)
                p.addLine(to: actual)
                ultimoControl = nil; ultimoCuadratico = nil
            case UInt8(ascii: "v"):
                guard let y = lector.numero() else { return p }
                actual = CGPoint(x: actual.x, y: (relativo ? actual.y : 0) + y)
                p.addLine(to: actual)
                ultimoControl = nil; ultimoCuadratico = nil
            case UInt8(ascii: "c"):
                guard let x1 = lector.numero(), let y1 = lector.numero(), let x2 = lector.numero(),
                      let y2 = lector.numero(), let x = lector.numero(), let y = lector.numero() else { return p }
                let c1 = CGPoint(x: base.x + x1, y: base.y + y1)
                let c2 = CGPoint(x: base.x + x2, y: base.y + y2)
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.addCurve(to: actual, control1: c1, control2: c2)
                ultimoControl = c2; ultimoCuadratico = nil
            case UInt8(ascii: "s"):
                guard let x2 = lector.numero(), let y2 = lector.numero(), let x = lector.numero(), let y = lector.numero() else { return p }
                let c1 = ultimoControl.map { CGPoint(x: 2 * actual.x - $0.x, y: 2 * actual.y - $0.y) } ?? actual
                let c2 = CGPoint(x: base.x + x2, y: base.y + y2)
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.addCurve(to: actual, control1: c1, control2: c2)
                ultimoControl = c2; ultimoCuadratico = nil
            case UInt8(ascii: "q"):
                guard let x1 = lector.numero(), let y1 = lector.numero(), let x = lector.numero(), let y = lector.numero() else { return p }
                let c1 = CGPoint(x: base.x + x1, y: base.y + y1)
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.addQuadCurve(to: actual, control: c1)
                ultimoCuadratico = c1; ultimoControl = nil
            case UInt8(ascii: "t"):
                guard let x = lector.numero(), let y = lector.numero() else { return p }
                let c1 = ultimoCuadratico.map { CGPoint(x: 2 * actual.x - $0.x, y: 2 * actual.y - $0.y) } ?? actual
                actual = CGPoint(x: base.x + x, y: base.y + y)
                p.addQuadCurve(to: actual, control: c1)
                ultimoCuadratico = c1; ultimoControl = nil
            case UInt8(ascii: "z"):
                p.closeSubpath()
                actual = inicio
                ultimoControl = nil; ultimoCuadratico = nil
                comando = 0
            default:
                lector.avanzar()
            }
        }
        return p
    }

    private struct Lector {
        let b: [UInt8]
        var i = 0
        init(_ b: [UInt8]) { self.b = b }

        func ver() -> UInt8? { i < b.count ? b[i] : nil }
        mutating func avanzar() { i += 1 }

        static func esComando(_ c: UInt8) -> Bool {
            switch c {
            case UInt8(ascii: "M"), UInt8(ascii: "m"), UInt8(ascii: "L"), UInt8(ascii: "l"), UInt8(ascii: "H"), UInt8(ascii: "h"),
                 UInt8(ascii: "V"), UInt8(ascii: "v"), UInt8(ascii: "C"), UInt8(ascii: "c"), UInt8(ascii: "S"), UInt8(ascii: "s"),
                 UInt8(ascii: "Q"), UInt8(ascii: "q"), UInt8(ascii: "T"), UInt8(ascii: "t"), UInt8(ascii: "Z"), UInt8(ascii: "z"):
                return true
            default:
                return false
            }
        }

        mutating func saltarSeparadores() {
            while i < b.count, b[i] == 32 || b[i] == 44 || b[i] == 10 || b[i] == 13 || b[i] == 9 { i += 1 }
        }

        /// Siguiente número; nil si lo que sigue es un comando o se acabó el texto.
        mutating func numero() -> CGFloat? {
            saltarSeparadores()
            guard i < b.count else { return nil }
            let ini = i
            if b[i] == 43 || b[i] == 45 { i += 1 } // + -
            var punto = false
            var digitos = false
            while i < b.count {
                let c = b[i]
                if c >= 48 && c <= 57 {
                    digitos = true; i += 1
                } else if c == 46 && !punto { // .
                    punto = true; i += 1
                } else if (c == 101 || c == 69) && digitos { // exponente
                    i += 1
                    if i < b.count, b[i] == 43 || b[i] == 45 { i += 1 }
                } else {
                    break
                }
            }
            guard digitos, let s = String(bytes: b[ini..<i], encoding: .ascii), let v = Double(s) else {
                i = ini
                return nil
            }
            return CGFloat(v)
        }
    }
}

extension Path {
    /// Trazo SVG como Path de SwiftUI.
    init(svg d: String) { self.init(TrazoSVG.path(d)) }
}
