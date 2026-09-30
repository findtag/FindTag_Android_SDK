# FindTag Android SDK 集成说明

## 1. 文档说明

本文为 FindTag Android SDK 专用集成文档，介绍 AAR 集成、权限配置及公开 API 的使用方式。

SDK 支持两种业务接入模式：

| 模式 | 适用场景 | 账号、设备关系与列表 |
| --- | --- | --- |
| `OFFICIAL` | 使用 Tag 官方用户体系 | 通过 SDK 完成 |
| `CUSTOMER_MANAGED` | 使用自有用户体系 | 通过 App 和自有后台完成 |

### 1.1 支持环境

- Android 10（API 29）及以上。
- Kotlin 或 Java 工程均可集成。
- 所有异步回调均在主线程执行，可直接更新 UI。

## 2. 添加 SDK

### 2.1 本地 AAR 方式

将 FindTag AAR 放入 App 模块的 `libs/` 目录：

```text
app/
└─ libs/
   └─ sdk-findtag-release_V1_0930.aar
```

在 App 模块 `build.gradle` 中添加：

```groovy
dependencies {
    implementation files('libs/sdk-findtag-release_V1_0930.aar')
    implementation 'org.jetbrains.kotlin:kotlin-stdlib:2.2.0'
}
```

### 2.2 混淆说明

使用本地 AAR 时，将以下内容加入项目的 `proguard-rules.pro`：

```proguard
-keep public class com.mytag.sdk.* { public protected *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
```

## 3. Manifest 与权限

### 3.1 Manifest 声明

SDK AAR 已声明所需权限，Gradle 会通过 Manifest Merge 合并到宿主 App。建议在最终 APK 的 Merged Manifest 中确认以下内容：

```xml
<uses-permission
    android:name="android.permission.BLUETOOTH"
    android:maxSdkVersion="30" />
<uses-permission
    android:name="android.permission.BLUETOOTH_ADMIN"
    android:maxSdkVersion="30" />
<uses-permission
    android:name="android.permission.ACCESS_FINE_LOCATION"
    android:maxSdkVersion="30" />
<uses-permission
    android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.INTERNET" />
```

SDK 只检查权限，不弹系统授权框。App 必须在调用扫描、绑定或找设备前申请动态权限。

### 3.2 运行时权限

| Android 版本 | 运行时申请 |
| --- | --- |
| Android 10–11（API 29–30） | `ACCESS_FINE_LOCATION` |
| Android 12+（API 31+） | `BLUETOOTH_SCAN`、`BLUETOOTH_CONNECT` |

Kotlin 示例：

```kotlin
private fun requiredBluetoothPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
```

权限不足时，SDK 返回稳定错误码 `permissionDenied`；蓝牙关闭或设备不支持 BLE 时返回 `bluetoothUnavailable`。

## 4. 初始化与释放

### 4.1 初始化配置

在自定义 `Application` 或业务入口初始化一次：

```kotlin
val error = TagSdk.initialize(
    applicationContext,
    TagSdkConfig(
        integrationMode = TagIntegrationMode.OFFICIAL,
        logEnabled = true
    )
)

if (error != null) {
    showError(error.code, error.message)
}
```

`TagSdkConfig` 参数说明：

| 参数 | 类型 | 必填/默认值 | 适用模式 | 说明 |
| --- | --- | --- | --- | --- |
| `integrationMode` | `TagIntegrationMode` | 必填 | 全部 | 1. `OFFICIAL`：使用 Tag 官方账号、设备和定位接口。<br>2. `CUSTOMER_MANAGED`：使用 App 自有用户体系。<br>初始化后不能在运行中切换，需先调用 `release()` 再重新初始化。 |
| `openApiCredential` | `TagOpenApiCredential?` | 可选；`null` | `CUSTOMER_MANAGED` | 查询定位数据的开放 API 凭证，包含已提供的 `apiKey` 和 `apiSecret`。需要调用 `getDeviceData()` 时配置；不查询定位数据可保持为 `null`。`OFFICIAL` 模式无需配置。 |
| `customerBindingTimeoutMs` | `Long` | 可选；`30_000L` | `CUSTOMER_MANAGED` | SDK 等待 `CustomerBindingHandler` 返回客户后台绑定结果的最长时间，单位毫秒，必须大于 `0`。超时返回 `customerBindingTimeout`。 |
| `customerBindingHandler` | `CustomerBindingHandler?` | 可选；`null` | `CUSTOMER_MANAGED` | 由客户自行实现，用于处理自有用户体系的设备绑定。 |
| `logEnabled` | `Boolean` | 可选；`true` | 全部 | 是否启用 SDK 诊断日志。联调和测试阶段建议保持开启；运行期也可通过 `TagSdk.setLogEnabled()` 切换。 |

`initialize()` 成功返回 `null`，失败返回 `TagError`。

### 4.2 SDK 版本

```kotlin
val version = TagSdk.getSdkVersion()
```

### 4.3 释放

不再使用 SDK 时调用：

```kotlin
TagSdk.release()
```

## 5. Tag 官方用户体系接口使用说明

### 5.1 账号接口

#### 5.1.1 注册

```kotlin
val request = TagRegisterRequest(
    username = username,
    password = password
)

TagSdk.register(request, object : TagCallback<TagAccount> {
    override fun onSuccess(data: TagAccount) {
        // 注册成功后仍需显式调用 login()。
        openLoginPage()
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

注册成功不会自动建立本地登录会话。应引导用户返回登录页并显式调用 `login()`。

#### 5.1.2 登录

```kotlin
TagSdk.login(
    TagLoginRequest(username, password),
    object : TagCallback<TagAccount> {
        override fun onSuccess(data: TagAccount) {
            openHomePage()
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

#### 5.1.3 获取当前账号

```kotlin
val account: TagAccount? = TagSdk.getCurrentAccount()
```

`TagAccount` 字段：

| 字段 | 说明 |
| --- | --- |
| `accountId` | Tag 账号标识 |
| `username` | 用户名 |
| `nickname` | 可空昵称 |
| `email` | 可空邮箱 |

#### 5.1.4 退出登录

退出账号时调用：

```kotlin
TagSdk.logout()
```

收到 `authenticationFailed` 时，跳转登录页让用户重新登录。

### 5.2 蓝牙状态与设备扫描

#### 5.2.1 监听蓝牙状态

```kotlin
private var bluetoothSubscription: TagSubscription? = null

bluetoothSubscription = TagSdk.observeBluetoothState { state ->
    when (state) {
        TagBluetoothState.POWERED_ON -> Unit
        TagBluetoothState.POWERED_OFF -> showBluetoothOff()
        TagBluetoothState.UNAUTHORIZED -> showPermissionHelp()
        TagBluetoothState.UNKNOWN -> Unit
    }
}

// 页面不再观察时取消订阅
bluetoothSubscription?.cancel()
```

#### 5.2.2 开始扫描

```kotlin
private var scanSubscription: TagSubscription? = null

scanSubscription = TagSdk.startScan(
    TagScanOptions(timeoutMs = 15_000L),
    object : TagScanListener {
        override fun onDeviceFound(device: TagDevice) {
            // 同一设备后续可能携带更新后的 RSSI，再次回调。
            updateDevice(device)
        }

        override fun onScanFinished(reason: TagScanFinishReason) {
            showScanFinished(reason.wireValue)
        }

        override fun onScanFailed(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

`TagDevice` 字段：

| 字段 | 说明 |
| --- | --- |
| `id` | 扫描设备标识，可用于列表去重 |
| `name` | 可空广播名称 |
| `rssi` | 最近一次信号强度 |
| `platformAddress` | Android 系统返回的蓝牙设备 MAC，可能为空 |
| `advertisedMac` | 广播中解析出的可空设备 MAC |

绑定和找设备必须直接使用扫描返回的 `TagDevice`，不要自行构造或持久化。

扫描结束原因：

| 枚举 | wireValue | 说明 |
| --- | --- | --- |
| `TIMEOUT` | `timeout` | 到达扫描超时 |
| `STOPPED` | `stopped` | 调用了 `stopScan()` |
| `OPERATION_STARTED` | `operationStarted` | 开始绑定或找设备业务，SDK 自动结束扫描 |

扫描失败通过 `onScanFailed()` 返回；重复开始扫描返回 `scanAlreadyRunning`。

#### 5.2.3 停止与取消扫描

```kotlin
TagSdk.stopScan()
```

主动停止会向当前 Listener 回调 `onScanFinished(STOPPED)`。

```kotlin
scanSubscription?.cancel()
```

页面销毁时可调用 `cancel()` 停止扫描并取消回调。

### 5.3 连接绑定与找设备

绑定和找设备操作按调用顺序串行执行。操作进行中建议禁用重复点击。

#### 5.3.1 连接并绑定

绑定必须使用本次扫描返回的 `TagDevice`：

```kotlin
TagSdk.connectAndBindDevice(
    selectedDevice,
    object : TagCallback<TagBindingInfo> {
        override fun onSuccess(data: TagBindingInfo) {
            // 保存或使用 data.primaryDeviceKey
            showBindingSuccess(data)
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

SDK 会自动完成设备绑定。请通过 `onSuccess()` 或 `onFailure()` 判断最终结果。

`TagBindingInfo` 返回本次绑定的主 Device Key：

| 字段 | 说明 |
| --- | --- |
| `primaryDeviceKey` | 主 Device Key |

TagError错误码及处理说明见[第 8 章：错误处理](#8-错误处理)。

#### 5.3.2 找设备

```kotlin
TagSdk.findDevice(
    selectedDevice,
    object : TagCallback<FindDeviceResult> {
        override fun onSuccess(data: FindDeviceResult) {
            // data.triggered == true 表示找设备指令已成功执行。
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

找设备完成后 SDK 自动断开。`battery` 不为空时可读取设备电量。

### 5.4 设备列表、修改、解绑与定位数据

#### 5.4.1 获取设备列表

```kotlin
TagSdk.getDeviceList(object : TagCallback<List<TagDeviceInfo>> {
    override fun onSuccess(data: List<TagDeviceInfo>) {
        renderDeviceList(data)
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

`TagDeviceInfo` 常用字段：

| 字段 | 说明 |
| --- | --- |
| `serverRecordId` | Tag 服务端设备关系记录 ID |
| `tagDeviceId` | 可空的较短设备业务编号；后台有返回时赋值 |
| `deviceName` | 设备名称；首次绑定默认使用蓝牙名称，支持修改 |
| `macAddresses` | MAC 地址 |
| `primaryDeviceKey` | 主 Device Key |
| `batteryLevel` | 可空服务端电量 |
| `deviceType` | 设备类型，可用于关联设备图标，支持修改 |
| `deviceModelRawValue` | 可空设备型号原始值 |
| `supportsElectronicFence` | 是否支持电子围栏 |
| `relationshipType` | 设备关系类型：`1` 为自己绑定的设备，`2` 为分享设备 |

绑定成功后可调用 `getDeviceList()` 刷新设备列表。

#### 5.4.2 修改设备信息

使用设备列表中的主 Device Key 修改设备名称和设备类型：

```kotlin
val request = TagDeviceUpdateRequest(
    deviceKey = device.primaryDeviceKey,
    deviceName = "My Tag",
    deviceType = "1"
)

TagSdk.updateDeviceInfo(request, object : TagCallback<Unit> {
    override fun onSuccess(data: Unit) {
        refreshDeviceList()
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

`deviceName` 和 `deviceType` 均不能为空。修改成功后可重新调用 `getDeviceList()` 刷新页面。

#### 5.4.3 解绑

直接传入设备列表返回的 `TagDeviceKey`：

```kotlin
TagSdk.unbindDevice(
    device.primaryDeviceKey,
    object : TagCallback<Unit> {
        override fun onSuccess(data: Unit) {
            removeFromUi(device)
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

解绑时设备无需在附近。

#### 5.4.4 查询定位数据

查询最新数据：

```kotlin
val query = TagDeviceDataQuery(
    deviceKey = device.primaryDeviceKey,
    preset = TagDeviceDataPreset.LATEST
)

TagSdk.getDeviceData(query, object : TagCallback<List<TagDeviceData>> {
    override fun onSuccess(data: List<TagDeviceData>) {
        val latest = data.firstOrNull()
        renderLocation(latest)
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

预设时间范围：

| 枚举 | 说明 |
| --- | --- |
| `LATEST` | 查询主 Key 及关联从 Key 的最新数据，可能返回多条 |
| `LAST_1_HOUR`、`LAST_2_HOURS`、`LAST_4_HOURS`、`LAST_6_HOURS` | 最近若干小时 |
| `CUSTOM` | 自定义起止时间 |

自定义时间：

```kotlin
val query = TagDeviceDataQuery(
    deviceKey = deviceKey,
    preset = TagDeviceDataPreset.CUSTOM,
    startTimeMs = startTimeMs,
    endTimeMs = endTimeMs
)
```

> [!TIP]
>
> `startTimeMs` 和 `endTimeMs` 使用 Unix 毫秒时间戳。预设查询不能同时携带 `startTimeMs/endTimeMs`；自定义查询必须同时提供有效起止时间且开始时间不能晚于结束时间。

`TagDeviceData` 字段：

| 字段 | 说明 |
| --- | --- |
| `deviceKey` | 本次查询使用的主 Device Key |
| `collectionTimeMs` | UTC Unix 毫秒时间戳 |
| `longitude` / `latitude` | WGS-84 坐标系的经度 / 纬度 |
| `batteryLevel` | 可空电量百分比，范围 `0～100` |
| `accuracyLevel` | 可空定位精度，单位为米（m），数值越小表示定位越精确 |
| `googleLocation` | 定位点类型：`true` 表示 G 点，`false` 表示 I 点 |

## 6. 自有用户体系接入

本节适用于 `TagIntegrationMode.CUSTOMER_MANAGED`。

### 6.1 使用说明

使用 `CUSTOMER_MANAGED` 时，双方职责如下：

| 业务能力 | 谁负责 | 说明 |
| --- | --- | --- |
| 账号注册 / 登录 / 退出 | App 与自有后台 | 使用现有业务接口；SDK 对应接口返回 `customerManagedOperation` |
| 设备列表 / 修改 / 解绑 | App 与自有后台 | 使用现有业务接口，不经过 SDK |
| 绑定（保存用户与设备关系） | App 与自有后台 | 在 `CustomerBindingHandler` 中请求自有后台，保存成功后再回调 `approved()` |
| 扫描 / 找设备 | Tag SDK | `startScan()`、`findDevice()` |
| 绑定（蓝牙侧） | Tag SDK | `connectAndBindDevice()` 自动完成连接、读 Key 与设备确认 |
| 定位数据查询 | Tag SDK | `getDeviceData()`，需在初始化时配置 `openApiCredential` |

### 6.2 初始化与绑定

> [!TIP]
> 调用 `TagSdk.initialize()` 时，必须在 `TagSdkConfig` 中设置 `customerBindingHandler`。

```kotlin
val bindingHandler = CustomerBindingHandler { request, completion ->
    val info = request.bindingInfo

    // 使用 App 已有的登录态和网络层请求自有后台。
    customerDeviceRepository.bindDevice(
        deviceKey = info.primaryDeviceKey.deviceKey,
        callback = { result ->
            result.fold(
                onSuccess = {
                    completion.complete(TagCustomerBindingDecision.approved())
                },
                onFailure = { cause ->
                    completion.complete(
                        TagCustomerBindingDecision.rejected(
                            TagCustomerBindingError(
                                message = "Binding rejected",
                                platformCause = cause
                            )
                        )
                    )
                }
            )
        }
    )
}

// 必须检查 initialize() 返回的初始化错误。
val initializationError = TagSdk.initialize(
    applicationContext,
    TagSdkConfig(
        integrationMode = TagIntegrationMode.CUSTOMER_MANAGED,
        // 必须设置自行实现的绑定处理器。
        customerBindingHandler = bindingHandler,
        customerBindingTimeoutMs = 30_000L,
        openApiCredential = TagOpenApiCredential(
            apiKey = providedApiKey,
            apiSecret = providedApiSecret
        ),
        logEnabled = true
    )
)

if (initializationError != null) {
    showError(initializationError.code, initializationError.message)
}
```

### 6.3 保存与恢复 Device Key

绑定时，客户后台必须记录当前用户与完整 `primaryDeviceKey.deviceKey` 的绑定关系。

需要调用 SDK 时直接恢复为 `TagDeviceKey`：

```kotlin
val deviceKey = TagDeviceKey(savedDeviceKey)
```

不要修改、截断或拼接 Device Key。

### 6.4 查询定位数据

初始化时配置提供的 `apiKey` 和 `apiSecret`。使用客户后台保存的主 Key 构造 `TagDeviceKey`，然后调用；服务端会通过主 Key 聚合对应附加 Key 的定位数据：

```kotlin
val deviceKey = TagDeviceKey(customerDevice.savedDeviceKey)

TagSdk.getDeviceData(
    TagDeviceDataQuery(
        deviceKey = deviceKey,
        preset = TagDeviceDataPreset.LATEST
    ),
    object : TagCallback<List<TagDeviceData>> {
        override fun onSuccess(data: List<TagDeviceData>) {
            renderLocation(data.firstOrNull())
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

## 7. 日志与问题排查

### 7.1 日志开关

日志默认开启。初始化时关闭：

```kotlin
TagSdkConfig(
    integrationMode = TagIntegrationMode.OFFICIAL,
    logEnabled = false
)
```

运行期间切换：

```kotlin
TagSdk.setLogEnabled(true)
TagSdk.setLogEnabled(false)
```

该开关控制 SDK 日志记录。

### 7.2 文件日志与导出

文件日志保留 5 天，可通过以下接口导出：

SDK 会自动隐藏账号凭证、完整 Device Key、定位信息及网络地址等敏感内容；导出的日志中，包含 Device Key 的蓝牙响应只保留脱敏摘要。

```kotlin
TagSdk.exportLogs(object : TagCallback<TagLogArchive> {
    override fun onSuccess(data: TagLogArchive) {
        // data.filePath 为 SDK 生成的 ZIP 临时文件。
        shareZipFile(data.filePath)
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

`TagLogArchive` 提供：

| 字段 | 说明 |
| --- | --- |
| `filePath` | ZIP 文件绝对路径 |
| `fileSizeBytes` | 文件大小 |
| `createdAtMs` | 创建时间，UTC Unix 毫秒 |

可使用现有上传流程或 `FileProvider` 分享导出的 ZIP 文件。

## 8. 错误处理

所有异步错误通过 `TagError` 返回：

| 字段 | 说明 |
| --- | --- |
| `code` | 稳定字符串错误码，业务判断应使用该字段 |
| `message` | 便于诊断的说明，不建议用于业务分支 |
| `serverCode` | 可空服务端业务码 |
| `platformCause` | 可空 Android 异常，仅用于诊断 |

公开错误码：

| 错误码 | 说明 | 错误码 | 说明 |
| --- | --- | --- | --- |
| `notInitialized` | SDK 尚未初始化 | `sdkAlreadyInitialized` | SDK 已经初始化，请勿重复初始化 |
| `invalidArgument` | 参数或配置无效 | `featureNotAvailable` | 当前平台或 SDK 版本不支持该功能 |
| `bluetoothUnavailable` | 设备不支持蓝牙或蓝牙未开启 | `permissionDenied` | App 尚未取得所需的蓝牙权限 |
| `scanAlreadyRunning` | 已有扫描任务正在运行 | `scanFailed` | 蓝牙扫描启动或运行失败 |
| `connectionFailed` | 设备连接失败 | `connectionTimeout` | 连接设备超时 |
| `serviceDiscoveryFailed` | 设备服务发现失败 | `notifyEnableFailed` | 设备通知开启失败 |
| `gattWriteFailed` | 数据发送失败 | `commandTimeout` | 等待设备响应超时 |
| `disconnected` | 操作过程中设备意外断开 | `sdkReleased` | SDK 释放导致当前操作结束 |
| `frameFormatError` | 设备返回的数据格式错误 | `payloadTooLarge` | 设备返回的数据长度超出限制 |
| `checksumError` | 设备返回的数据校验失败 | `responseMismatch` | 设备响应与当前操作不匹配 |
| `unknownResponse` | 收到无法识别的设备响应 | `deviceRejected` | 设备拒绝当前操作 |
| `keyMissing` | 未能从设备取得 Device Key | `bindingUnsupported` | 保留错误码；V1 设备现已支持绑定 |
| `alreadyBound` | 当前账号已绑定该设备 |  |  |
| `customerManagedOperation` | 当前接口应由自有用户体系处理 | `customerBindingHandlerMissing` | 未配置自有用户体系绑定处理器 |
| `customerBindingRejected` | 自有用户体系拒绝绑定 | `customerBindingTimeout` | 等待自有用户体系处理绑定超时 |
| `openApiCredentialMissing` | 开放 API 凭证未配置或无效 | `openApiDeviceKeyUnsupported` | 当前 Device Key 暂不支持开放 API |
| `networkError` | 网络请求失败 | `authenticationFailed` | 登录状态失效或鉴权失败 |
| `serverError` | 服务端拒绝或返回异常数据 | `logExportFailed` | 日志导出失败 |

官方用户体系重复绑定当前账号已经拥有的设备时，SDK 会核对设备列表；列表中存在相同 `primaryDeviceKey` 时直接断开设备并返回 `alreadyBound`，不再向设备发送绑定结果指令。其他服务端拒绝统一返回 `serverError`，具体提示使用 `message`，`serverCode` 仅用于问题排查。

自有用户体系应在 `CustomerBindingHandler` 中自行判断重复绑定；同一用户与同一 Device Key 已存在绑定关系时，建议直接返回 `approved()`。

建议统一处理：

```kotlin
private fun handleSdkError(error: TagError) {
    when (error.code) {
        TagErrorCode.PERMISSION_DENIED -> requestBluetoothPermissions()
        TagErrorCode.BLUETOOTH_UNAVAILABLE -> showEnableBluetoothGuide()
        TagErrorCode.ALREADY_BOUND -> showAlreadyBound()
        TagErrorCode.AUTHENTICATION_FAILED -> openLoginPage()
        else -> showError(error.code, error.message)
    }
}
```

业务判断使用 `error.code`。

## 9. SDK修订记录

**V1_0930** (2026.09.30)

- 新增 V1 设备绑定支持

**V1_0828** (2026.08.28)

- Tag基础功能
