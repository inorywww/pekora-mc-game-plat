// Mac 隔离测试编码。T1 固定 5 fps，正式联机按实际捕获时间写入。读取客户端原图，静音、逐帧、无裁切和缩放。
import Foundation
import AVFoundation
import ImageIO

struct CaptureError: Error {
    let reason: String
    init(_ reason: String) { self.reason = reason }
}

func readFrame(_ path: String, _ pool: CVPixelBufferPool) throws -> CVPixelBuffer {
    let url = URL(fileURLWithPath: path)
    guard let source = CGImageSourceCreateWithURL(url as CFURL, nil),
          let image = CGImageSourceCreateImageAtIndex(source, 0, nil),
          image.width == 1920, image.height == 1080 else {
        throw CaptureError("无法读取 1920×1080 原图 \(path)")
    }
    var output: CVPixelBuffer?
    guard CVPixelBufferPoolCreatePixelBuffer(nil, pool, &output) == kCVReturnSuccess,
          let buffer = output, CVPixelBufferLockBaseAddress(buffer, []) == kCVReturnSuccess else {
        throw CaptureError("无法分配帧缓冲")
    }
    defer { CVPixelBufferUnlockBaseAddress(buffer, []) }
    let flags = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.noneSkipFirst.rawValue
    guard let base = CVPixelBufferGetBaseAddress(buffer),
          let context = CGContext(data: base, width: 1920, height: 1080, bitsPerComponent: 8,
                                  bytesPerRow: CVPixelBufferGetBytesPerRow(buffer),
                                  space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: flags) else {
        throw CaptureError("无法绘制原图")
    }
    context.setBlendMode(.copy)
    context.draw(image, in: CGRect(x: 0, y: 0, width: 1920, height: 1080))
    return buffer
}

func encode(to output: URL, frames: [String], live: Bool) async throws {
    guard !FileManager.default.fileExists(atPath: output.path) else { throw CaptureError("输出已存在") }
    var times: [CMTime] = []
    for (index, path) in frames.enumerated() {
        if !live {
            times.append(CMTime(value: Int64(index), timescale: 5))
            continue
        }
        let name = URL(fileURLWithPath: path).deletingPathExtension().lastPathComponent
        guard name.hasPrefix("live-"), let ms = Int64(name.dropFirst(5)), ms >= 0, ms < 60000,
              (index == 0 ? ms == 0 : ms > times[index - 1].value) else {
            throw CaptureError("录屏帧时间戳异常 " + name)
        }
        times.append(CMTime(value: ms, timescale: 1000))
    }
    let step = live ? CMTime(value: 50, timescale: 1000) : CMTime(value: 1, timescale: 5)
    let duration = times.last! + step
    let fps = live ? 20 : 5
    let writer = try AVAssetWriter(outputURL: output, fileType: .mp4)
    let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
        AVVideoCodecKey: AVVideoCodecType.h264,
        AVVideoWidthKey: 1920, AVVideoHeightKey: 1080,
        AVVideoCompressionPropertiesKey: [
            AVVideoAverageBitRateKey: 6_000_000, AVVideoExpectedSourceFrameRateKey: fps,
            AVVideoMaxKeyFrameIntervalKey: fps, AVVideoAllowFrameReorderingKey: false
        ]
    ])
    let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input,
        sourcePixelBufferAttributes: [
            kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
            kCVPixelBufferWidthKey as String: 1920, kCVPixelBufferHeightKey as String: 1080
        ])
    guard writer.canAdd(input) else { throw CaptureError("无法写入视频轨道") }
    writer.movieTimeScale = 1000
    input.mediaTimeScale = 1000
    writer.add(input)
    guard writer.startWriting() else { throw writer.error ?? CaptureError("无法启动编码") }
    writer.startSession(atSourceTime: .zero)
    guard let pool = adaptor.pixelBufferPool else { throw CaptureError("帧缓冲池不可用") }
    for (index, path) in frames.enumerated() {
        while !input.isReadyForMoreMediaData {
            guard writer.status == .writing else { throw writer.error ?? CaptureError("编码中断") }
            try await Task.sleep(nanoseconds: 5_000_000)
        }
        try autoreleasepool {
            let buffer = try readFrame(path, pool)
            guard adaptor.append(buffer, withPresentationTime: times[index]) else {
                throw writer.error ?? CaptureError("写帧失败 \(index)")
            }
        }
    }
    writer.endSession(atSourceTime: duration)
    input.markAsFinished()
    await writer.finishWriting()
    guard writer.status == .completed else { throw writer.error ?? CaptureError("视频未完成") }
    let asset = AVURLAsset(url: output)
    let tracks = try await asset.loadTracks(withMediaType: .video)
    guard tracks.count == 1,
          try await tracks[0].load(.naturalSize) == CGSize(width: 1920, height: 1080),
          try await asset.load(.duration) == duration else { throw CaptureError("短片规格不符") }
    let rate = try await tracks[0].load(.nominalFrameRate)
    guard live || rate == 5 else { throw CaptureError("原型帧率不符") }
    print("1920×1080  \(frames.count) 帧  \(duration.seconds) 秒  \(output.lastPathComponent)")
}

do {
    let live = CommandLine.arguments.dropFirst().first == "--live"
    let args = Array(CommandLine.arguments.dropFirst(live ? 1 : 0))
    guard args.count > 2 else { throw CaptureError("请指定输出路径和原图") }
    try await encode(to: URL(fileURLWithPath: args[1]), frames: Array(args.dropFirst(2)), live: live)
} catch {
    print("德州短片失败 \(error)")
    exit(1)
}
