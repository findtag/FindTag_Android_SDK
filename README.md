# FindTag Android SDK

Supports both the FindTag user system and customer-managed user systems.

- `OFFICIAL`: FindTag manages user accounts, device relationships, and device lists.
- `CUSTOMER_MANAGED`: Your app and backend manage users and device relationships.
- `Bluetooth`: Scan for and bind nearby FindTag devices over Bluetooth Low Energy (BLE).

This repository provides the FindTag Android SDK, a demo application, and integration guides in Chinese and English.

## System Architecture

![FindTag System Architecture](docs/findtag-sdk-system-architecture.svg)

## SDK Version

- Current version: `V1_0930`
- SDK file: [sdk-findtag-release_V1_0930.aar](libs/sdk-findtag-release_V1_0930.aar)

## Integration Guides

- [English integration guide](docs/tag-sdk-android-integration-guide-en.md)

- [中文接入指南](docs/tag-sdk-android-integration-guide-zh.md)



## Repository Structure

```text
FindTag_Android_SDK/
├── libs/       # FindTag SDK AAR / FindTag SDK 文件
├── demo/       # Android demo project / Android 示例工程
├── docs/       # Integration guides / 中英文接入文档
├── LICENSE
└── README.md
```

## License

This project is licensed under the [MIT License](LICENSE).
