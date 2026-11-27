import CoreGraphics
import UIKit
import Vision

/// Foto lista para mandar: chica, sin metadatos y con rostros y placas difuminados.
struct FotoProcesada {
    let jpeg: Data
    let vista: UIImage
    let rostros: Int
    let placas: Int
    let calidad: CalidadFoto.Resultado
}

/// Todo esto pasa EN EL TELÉFONO, antes de que la foto salga (igual que en Android):
///  1. Se reduce a 1600 px y se endereza.
///  2. Se revisa si se ve (oscura / borrosa) → si no, se le dice al vecino.
///  3. Vision encuentra rostros y textos tipo placa → se pixelan (no se puede revertir).
///  4. Se vuelve a codificar en JPEG: así se borran los metadatos (EXIF, GPS de la cámara).
enum ProcesadorFoto {
    enum Falla: Error { case imagen }

    static func procesar(_ original: UIImage) async throws -> FotoProcesada {
        try await Task.detached(priority: .userInitiated) { try procesarAhora(original) }.value
    }

    static func procesarAhora(_ original: UIImage) throws -> FotoProcesada {
        let base = escalar(original, maxLado: 1600)
        guard let cg = base.cgImage else { throw Falla.imagen }
        let w = cg.width
        let h = cg.height
        let calidad = evaluarCalidad(cg)

        let caras = VNDetectFaceRectanglesRequest()
        let textos = VNRecognizeTextRequest()
        textos.recognitionLevel = .accurate
        textos.usesLanguageCorrection = false
        textos.minimumTextHeight = 0.02
        try? VNImageRequestHandler(cgImage: cg, orientation: .up, options: [:]).perform([caras, textos])

        func caja(_ bb: CGRect, crecer f: CGFloat) -> CGRect {
            // Vision usa coordenadas normalizadas con origen abajo a la izquierda.
            let r = CGRect(x: bb.minX * CGFloat(w), y: (1 - bb.maxY) * CGFloat(h), width: bb.width * CGFloat(w), height: bb.height * CGFloat(h))
            return r.insetBy(dx: -r.width * f, dy: -r.height * f).intersection(CGRect(x: 0, y: 0, width: w, height: h)).integral
        }

        var regiones: [CGRect] = []
        let rostros = caras.results ?? []
        for o in rostros { regiones.append(caja(o.boundingBox, crecer: 0.25)) }
        var placas = 0
        for o in textos.results ?? [] {
            if let t = o.topCandidates(1).first?.string, Placas.pareceplaca(t) {
                regiones.append(caja(o.boundingBox, crecer: 0.2))
                placas += 1
            }
        }
        let limpia = pixelar(cg, regiones) ?? cg
        return FotoProcesada(jpeg: comprimir(limpia), vista: UIImage(cgImage: limpia), rostros: rostros.count, placas: placas, calidad: calidad)
    }

    static func escalar(_ img: UIImage, maxLado: CGFloat) -> UIImage {
        let lado = max(img.size.width, img.size.height)
        let k = min(1, maxLado / max(lado, 1))
        let tam = CGSize(width: (img.size.width * k).rounded(), height: (img.size.height * k).rounded())
        let formato = UIGraphicsImageRendererFormat()
        formato.scale = 1
        formato.opaque = true
        // Dibujar con el renderer endereza la foto según su orientación.
        return UIGraphicsImageRenderer(size: tam, format: formato).image { _ in img.draw(in: CGRect(origin: .zero, size: tam)) }
    }

    static func evaluarCalidad(_ cg: CGImage) -> CalidadFoto.Resultado {
        let ancho = 256
        let alto = max(3, Int((CGFloat(ancho) * CGFloat(cg.height) / CGFloat(cg.width)).rounded()))
        var luma = [UInt8](repeating: 0, count: ancho * alto)
        let ok: Bool = luma.withUnsafeMutableBytes { buf in
            guard let ctx = CGContext(data: buf.baseAddress, width: ancho, height: alto, bitsPerComponent: 8, bytesPerRow: ancho,
                                      space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue) else { return false }
            ctx.interpolationQuality = .medium
            ctx.draw(cg, in: CGRect(x: 0, y: 0, width: ancho, height: alto))
            return true
        }
        return ok ? CalidadFoto.evaluar(luma, ancho: ancho, alto: alto) : .buena
    }

    /// Pixelado fuerte: no se puede revertir (a diferencia de un desenfoque suave).
    static func pixelar(_ cg: CGImage, _ regiones: [CGRect]) -> CGImage? {
        guard !regiones.isEmpty else { return cg }
        let w = cg.width
        let h = cg.height
        guard let ctx = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0,
                                  space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return nil }
        ctx.draw(cg, in: CGRect(x: 0, y: 0, width: w, height: h))
        for r in regiones where r.width >= 4 && r.height >= 4 {
            guard let recorte = cg.cropping(to: r) else { continue }
            let pw = max(1, Int(r.width) / 14)
            let ph = max(1, Int(r.height) / 14)
            guard let chico = CGContext(data: nil, width: pw, height: ph, bitsPerComponent: 8, bytesPerRow: 0,
                                        space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { continue }
            chico.interpolationQuality = .medium
            chico.draw(recorte, in: CGRect(x: 0, y: 0, width: pw, height: ph))
            guard let bloques = chico.makeImage() else { continue }
            ctx.interpolationQuality = .none
            // CGContext tiene el origen abajo: se voltea la caja.
            ctx.draw(bloques, in: CGRect(x: r.minX, y: CGFloat(h) - r.maxY, width: r.width, height: r.height))
        }
        return ctx.makeImage()
    }

    /// JPEG de máximo ~450 KB (el puente acepta hasta 1.5 MB).
    static func comprimir(_ cg: CGImage) -> Data {
        let img = UIImage(cgImage: cg)
        var q: CGFloat = 0.82
        while true {
            let datos = img.jpegData(compressionQuality: q) ?? Data()
            if datos.count <= 450_000 || q <= 0.45 { return datos }
            q -= 0.1
        }
    }
}
