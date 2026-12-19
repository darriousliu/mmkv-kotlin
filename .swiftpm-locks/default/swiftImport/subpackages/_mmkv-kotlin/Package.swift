// swift-tools-version: 5.9
import PackageDescription
let package = Package(
  name: "_mmkv-kotlin",
  platforms: [
    .iOS("15.0")
  ],
  products: [
    .library(
      name: "_mmkv-kotlin",
      type: .none,
      targets: ["_mmkv-kotlin"]
    )
  ],
  dependencies: [
    .package(
      url: "https://github.com/Tencent/MMKV.git",
      from: "2.5.0"
    )
  ],
  targets: [
    .target(
      name: "_mmkv-kotlin",
      dependencies: [
        .product(
          name: "MMKV",
          package: "MMKV"
        )
      ]
    )
  ]
)
