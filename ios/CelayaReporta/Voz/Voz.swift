import AVFoundation
import Observation
import Speech
import SwiftUI

/// Lee en voz alta (español de México) cuando el vecino activa "Leer en voz alta".
final class Lector {
    private let sintetizador = AVSpeechSynthesizer()

    func decir(_ texto: String) {
        sintetizador.stopSpeaking(at: .immediate)
        let u = AVSpeechUtterance(string: texto)
        u.voice = AVSpeechSynthesisVoice(language: "es-MX") ?? AVSpeechSynthesisVoice(language: "es-ES")
        u.rate = AVSpeechUtteranceDefaultSpeechRate * 0.95
        sintetizador.speak(u)
    }

    func callar() { sintetizador.stopSpeaking(at: .immediate) }
}

/// Dictado con la voz: escucha y va escribiendo (reconocimiento de Apple, es-MX).
@MainActor
@Observable
final class Dictado {
    var texto = ""
    var escuchando = false
    var error: String?

    private let reconocedor = SFSpeechRecognizer(locale: Locale(identifier: "es-MX"))
    private let motor = AVAudioEngine()
    private var pedido: SFSpeechAudioBufferRecognitionRequest?
    private var tarea: SFSpeechRecognitionTask?

    func iniciar() async {
        texto = ""
        error = nil
        let permitido = await withCheckedContinuation { k in
            SFSpeechRecognizer.requestAuthorization { k.resume(returning: $0 == .authorized) }
        }
        let micro = await AVAudioApplication.requestRecordPermission()
        guard permitido, micro else {
            error = "Para dictar, permite el micrófono y el reconocimiento de voz en Ajustes del iPhone."
            return
        }
        guard let reconocedor, reconocedor.isAvailable else {
            error = "El dictado no está disponible en este momento."
            return
        }
        do {
            let sesion = AVAudioSession.sharedInstance()
            try sesion.setCategory(.record, mode: .measurement, options: .duckOthers)
            try sesion.setActive(true, options: .notifyOthersOnDeactivation)
            let p = SFSpeechAudioBufferRecognitionRequest()
            p.shouldReportPartialResults = true
            pedido = p
            let entrada = motor.inputNode
            entrada.removeTap(onBus: 0)
            entrada.installTap(onBus: 0, bufferSize: 1024, format: entrada.outputFormat(forBus: 0)) { b, _ in p.append(b) }
            motor.prepare()
            try motor.start()
            escuchando = true
            tarea = reconocedor.recognitionTask(with: p) { [weak self] r, e in
                Task { @MainActor in
                    guard let self else { return }
                    if let r { self.texto = r.bestTranscription.formattedString }
                    if e != nil || (r?.isFinal ?? false) { self.detener() }
                }
            }
        } catch {
            self.error = "No se pudo usar el micrófono."
            detener()
        }
    }

    func detener() {
        guard escuchando || motor.isRunning else { return }
        motor.stop()
        motor.inputNode.removeTap(onBus: 0)
        pedido?.endAudio()
        tarea?.cancel()
        pedido = nil
        tarea = nil
        escuchando = false
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }
}

/// Hoja de dictado: micrófono que late mientras escucha y el texto en vivo.
struct HojaDictado: View {
    var alTerminar: (String) -> Void
    @State private var dictado = Dictado()
    @Environment(\.dismiss) private var cerrar
    @Environment(\.tema) private var tema

    var body: some View {
        VStack(spacing: 18) {
            Text(dictado.escuchando ? "Te escucho…" : "Dictar").estilo(.headlineSmall).foregroundStyle(tema.sobreSuperficie)
            Ciclo(1.4) { p in
                ZStack {
                    if dictado.escuchando {
                        Circle().fill(tema.primario.opacity((1 - p) * 0.25)).frame(width: 84 + p * 60, height: 84 + p * 60)
                    }
                    Image(systemName: "mic.fill").font(.system(size: 34, weight: .semibold)).foregroundStyle(.white)
                        .frame(width: 84, height: 84).background(Circle().fill(tema.primario))
                }
                .frame(width: 150, height: 150)
            }
            Text(dictado.error ?? (dictado.texto.isEmpty ? "Habla con calma: dónde está y qué pasa." : dictado.texto))
                .estilo(.bodyLarge)
                .foregroundStyle(dictado.error == nil ? tema.sobreSuperficie : tema.error)
                .multilineTextAlignment(.center)
                .frame(minHeight: 60)
            BotonPrincipal("Listo", icono: "checkmark") {
                dictado.detener()
                if !dictado.texto.isEmpty { alTerminar(dictado.texto) }
                cerrar()
            }
        }
        .padding(24)
        .task { await dictado.iniciar() }
        .onDisappear { dictado.detener() }
        .presentationDetents([.medium])
    }
}
