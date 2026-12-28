// 仅在 Mac 的隔离 T1 副本编码。读取客户端原图，静音、逐帧、无裁切和缩放。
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

func encode(to output: URL, frames: [String]) async throws {
    let writer = try AVAssetWriter(outputURL: output, fileType: .mp4)
    let input = AVAssetWriterInput(mediaType: .video, outputSettings: [
        AVVideoCodecKey: AVVideoCodecType.h264,
        AVVideoWidthKey: 1920, AVVideoHeightKey: 1080,
        AVVideoCompressionPropertiesKey: [
            AVVideoAverageBitRateKey: 6_000_000, AVVideoExpectedSourceFrameRateKey: 5,
            AVVideoMaxKeyFrameIntervalKey: 5, AVVideoAllowFrameReorderingKey: false
        ]
    ])
    let adaptor = AVAssetWriterInputPixelBufferAdaptor(assetWriterInput: input,
        sourcePixelBufferAttributes: [
            kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_32BGRA,
            kCVPixelBufferWidthKey as String: 1920, kCVPixelBufferHeightKey as String: 1080
        ])
    guard writer.canAdd(input) else { throw CaptureError("无法写入视频轨道") }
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
            guard adaptor.append(buffer, withPresentationTime: CMTime(value: Int64(index), timescale: 5)) else {
                throw writer.error ?? CaptureError("写帧失败 \(index)")
            }
        }
    }
    let duration = CMTime(value: Int64(frames.count), timescale: 5)
    writer.endSession(atSourceTime: duration)
    input.markAsFinished()
    await writer.finishWriting()
    guard writer.status == .completed else { throw writer.error ?? CaptureError("视频未完成") }
    let asset = AVURLAsset(url: output)
    let tracks = try await asset.loadTracks(withMediaType: .video)
    guard tracks.count == 1,
          try await tracks[0].load(.naturalSize) == CGSize(width: 1920, height: 1080),
          try await tracks[0].load(.nominalFrameRate) == 5,
          try await asset.load(.duration) == duration else { throw CaptureError("短片规格不符") }
}

do {
    let args = CommandLine.arguments
    guard args.count > 2 else { throw CaptureError("请指定输出路径和原图") }
    try await encode(to: URL(fileURLWithPath: args[1]), frames: Array(args.dropFirst(2)))
} catch {
    print("T1 短片失败 \(error)")
    exit(1)
}
