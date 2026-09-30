# FindTag Android SDK Integration Guide

## 1. Overview

This guide explains how to integrate the FindTag Android SDK, configure permissions, and use its public APIs.

The SDK supports two integration modes:

| Mode | Use case | Accounts, device relationships, and device lists |
| --- | --- | --- |
| `OFFICIAL` | Use the official Tag user system | Managed through the SDK |
| `CUSTOMER_MANAGED` | Use your own user system | Managed by your app and backend |

### 1.1 Requirements

- Android 10 (API 29) or later.
- Kotlin and Java projects are supported.
- All asynchronous callbacks are delivered on the main thread and may update the UI directly.

## 2. Add the SDK

### 2.1 Local AAR

Place the FindTag AAR in the App module's `libs/` directory:

```text
app/
└─ libs/
   └─ sdk-findtag-release_V1_0930.aar
```

Add the following dependencies to the App module's `build.gradle`:

```groovy
dependencies {
    implementation files('libs/sdk-findtag-release_V1_0930.aar')
    implementation 'org.jetbrains.kotlin:kotlin-stdlib:2.2.0'
}
```

### 2.2 Obfuscation

When using a local AAR, add the following rules to your project's `proguard-rules.pro`:

```proguard
-keep public class com.mytag.sdk.* { public protected *; }
-keepattributes Signature,InnerClasses,EnclosingMethod
```

## 3. Manifest and Permissions

### 3.1 Manifest Declarations

The SDK AAR declares the required permissions. Gradle merges them into the host App through Manifest Merge. Verify the following entries in the final APK's Merged Manifest:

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

The SDK only checks permissions and does not display system permission dialogs. The App must request runtime permissions before scanning, binding, or finding a device.

### 3.2 Runtime Permissions

| Android version | Runtime permissions |
| --- | --- |
| Android 10–11 (API 29–30) | `ACCESS_FINE_LOCATION` |
| Android 12+ (API 31+) | `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` |

Kotlin example:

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

The SDK returns `permissionDenied` when the required permission is missing. It returns `bluetoothUnavailable` when Bluetooth is disabled or the device does not support BLE.

## 4. Initialization and Release

### 4.1 Initialization Configuration

Initialize the SDK once in a custom `Application` or at your business entry point:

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

`TagSdkConfig` parameters:

| Parameter | Type | Required/default | Applicable mode | Description |
| --- | --- | --- | --- | --- |
| `integrationMode` | `TagIntegrationMode` | Required | All | 1. `OFFICIAL`: use the official Tag account, device, and location APIs.<br>2. `CUSTOMER_MANAGED`: use your App's own user system.<br>The mode cannot be changed after initialization. Call `release()` before initializing again with another mode. |
| `openApiCredential` | `TagOpenApiCredential?` | Optional; `null` | `CUSTOMER_MANAGED` | Open API credentials for location queries, containing the provided `apiKey` and `apiSecret`. Configure this value when using `getDeviceData()`. It may remain `null` if location data is not required. It is not required in `OFFICIAL` mode. |
| `customerBindingTimeoutMs` | `Long` | Optional; `30_000L` | `CUSTOMER_MANAGED` | Maximum time, in milliseconds, that the SDK waits for `CustomerBindingHandler` to return the customer backend binding result. The value must be greater than `0`. A timeout returns `customerBindingTimeout`. |
| `customerBindingHandler` | `CustomerBindingHandler?` | Optional; `null` | `CUSTOMER_MANAGED` | Your implementation that handles device binding in your own user system. |
| `logEnabled` | `Boolean` | Optional; `true` | All | Enables SDK diagnostic logs. Keep logging enabled during integration and testing. It can also be changed at runtime through `TagSdk.setLogEnabled()`. |

`initialize()` returns `null` on success or a `TagError` on failure.

### 4.2 SDK Version

```kotlin
val version = TagSdk.getSdkVersion()
```

### 4.3 Release

Call the following method when the SDK is no longer needed:

```kotlin
TagSdk.release()
```

## 5. Official Tag User System

### 5.1 Account APIs

#### 5.1.1 Register

```kotlin
val request = TagRegisterRequest(
    username = username,
    password = password
)

TagSdk.register(request, object : TagCallback<TagAccount> {
    override fun onSuccess(data: TagAccount) {
        // Registration does not log the user in automatically.
        openLoginPage()
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

Successful registration does not create a local login session. Return the user to the login page and call `login()` explicitly.

#### 5.1.2 Login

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

#### 5.1.3 Get the Current Account

```kotlin
val account: TagAccount? = TagSdk.getCurrentAccount()
```

`TagAccount` fields:

| Field | Description |
| --- | --- |
| `accountId` | Tag account identifier |
| `username` | Username |
| `nickname` | Optional nickname |
| `email` | Optional email address |

#### 5.1.4 Logout

Call the following method when the user logs out:

```kotlin
TagSdk.logout()
```

When `authenticationFailed` is received, open the login page and ask the user to log in again.

### 5.2 Bluetooth State and Device Scanning

#### 5.2.1 Observe Bluetooth State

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

// Cancel the subscription when the page no longer observes Bluetooth state.
bluetoothSubscription?.cancel()
```

#### 5.2.2 Start Scanning

```kotlin
private var scanSubscription: TagSubscription? = null

scanSubscription = TagSdk.startScan(
    TagScanOptions(timeoutMs = 15_000L),
    object : TagScanListener {
        override fun onDeviceFound(device: TagDevice) {
            // The same device may be reported again with an updated RSSI.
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

`TagDevice` fields:

| Field | Description |
| --- | --- |
| `id` | Scan device identifier that can be used to deduplicate list items |
| `name` | Optional advertised name |
| `rssi` | Most recently reported signal strength |
| `platformAddress` | Bluetooth device MAC address returned by Android; may be empty |
| `advertisedMac` | Optional device MAC address parsed from the advertisement |

Use the `TagDevice` returned by the current scan directly for binding and finding a device. Do not construct or persist it yourself.

Scan finish reasons:

| Enum | wireValue | Description |
| --- | --- | --- |
| `TIMEOUT` | `timeout` | The scan timed out |
| `STOPPED` | `stopped` | `stopScan()` was called |
| `OPERATION_STARTED` | `operationStarted` | The SDK automatically stopped scanning because a bind or find-device operation started |

Scan failures are delivered through `onScanFailed()`. Starting another scan while one is active returns `scanAlreadyRunning`.

#### 5.2.3 Stop or Cancel Scanning

```kotlin
TagSdk.stopScan()
```

An explicit stop delivers `onScanFinished(STOPPED)` to the current listener.

```kotlin
scanSubscription?.cancel()
```

Call `cancel()` when the page is destroyed to stop scanning and cancel callbacks.

### 5.3 Binding and Finding a Device

Bind and find-device operations run serially in invocation order. Disable repeated taps while an operation is running.

#### 5.3.1 Connect and Bind

Binding must use the `TagDevice` returned by the current scan:

```kotlin
TagSdk.connectAndBindDevice(
    selectedDevice,
    object : TagCallback<TagBindingInfo> {
        override fun onSuccess(data: TagBindingInfo) {
            // Save or use data.primaryDeviceKey.
            showBindingSuccess(data)
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

The SDK completes device binding automatically. Use `onSuccess()` or `onFailure()` as the final result.

`TagBindingInfo` returns the primary Device Key from this binding:

| Field | Description |
| --- | --- |
| `primaryDeviceKey` | Primary Device Key |

See [Chapter 8: Error Handling](#8-error-handling) for `TagError` codes and recommended handling.

#### 5.3.2 Find a Device

```kotlin
TagSdk.findDevice(
    selectedDevice,
    object : TagCallback<FindDeviceResult> {
        override fun onSuccess(data: FindDeviceResult) {
            // data.triggered == true means that the find-device command succeeded.
        }

        override fun onFailure(error: TagError) {
            showError(error.code, error.message)
        }
    }
)
```

The SDK disconnects automatically when the operation finishes. Device battery information is available when `battery` is not `null`.

### 5.4 Device List, Update, Unbind, and Location Data

#### 5.4.1 Get the Device List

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

Common `TagDeviceInfo` fields:

| Field | Description |
| --- | --- |
| `serverRecordId` | Device relationship record ID on the Tag server |
| `tagDeviceId` | Optional short device business identifier; populated when returned by the backend |
| `deviceName` | Device name; defaults to the Bluetooth name on first binding and can be updated |
| `macAddresses` | MAC addresses |
| `primaryDeviceKey` | Primary Device Key |
| `batteryLevel` | Optional server-side battery value |
| `deviceType` | Device type used to select the device icon; can be updated |
| `deviceModelRawValue` | Optional raw device model value |
| `supportsElectronicFence` | Whether the device supports the electronic fence feature |
| `relationshipType` | Device relationship type: `1` for a device bound by the current user, `2` for a shared device |

Call `getDeviceList()` after a successful binding to refresh the device list.

#### 5.4.2 Update Device Information

Use the primary Device Key from the device list to update the device name and type:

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

`deviceName` and `deviceType` must not be empty. Call `getDeviceList()` again after a successful update to refresh the UI.

#### 5.4.3 Unbind

Pass the `TagDeviceKey` returned by the device list:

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

The device does not need to be nearby when it is unbound.

#### 5.4.4 Query Location Data

Query the latest data:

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

Preset time ranges:

| Enum | Description |
| --- | --- |
| `LATEST` | Query the latest data for the primary Key and its associated secondary Keys; multiple items may be returned |
| `LAST_1_HOUR`, `LAST_2_HOURS`, `LAST_4_HOURS`, `LAST_6_HOURS` | The most recent number of hours |
| `CUSTOM` | A custom start and end time |

Custom time range:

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
> `startTimeMs` and `endTimeMs` are Unix timestamps in milliseconds. Preset queries must not include `startTimeMs/endTimeMs`. Custom queries must provide both valid timestamps, and the start time must not be later than the end time.

`TagDeviceData` fields:

| Field | Description |
| --- | --- |
| `deviceKey` | Primary Device Key used for this query |
| `collectionTimeMs` | UTC Unix timestamp in milliseconds |
| `longitude` / `latitude` | Longitude and latitude in the WGS-84 coordinate system |
| `batteryLevel` | Optional battery percentage in the range `0–100` |
| `accuracyLevel` | Optional location accuracy in meters (m); a smaller value indicates greater accuracy |
| `googleLocation` | Location point type: `true` indicates a G point and `false` indicates an I point |

## 6. Customer-Managed User System

This chapter applies to `TagIntegrationMode.CUSTOMER_MANAGED`.

### 6.1 Responsibilities

In `CUSTOMER_MANAGED` mode, responsibilities are divided as follows:

| Capability | Owner | Description |
| --- | --- | --- |
| Account registration, login, and logout | App and customer backend | Use your existing business APIs; the corresponding SDK APIs return `customerManagedOperation` |
| Device list, update, and unbind | App and customer backend | Use your existing business APIs without going through the SDK |
| Binding: save the user-device relationship | App and customer backend | Request the customer backend from `CustomerBindingHandler` and call `approved()` only after the relationship has been saved |
| Scan and find device | Tag SDK | `startScan()` and `findDevice()` |
| Binding: Bluetooth operations | Tag SDK | `connectAndBindDevice()` automatically connects, reads the Key, and confirms the device |
| Location data query | Tag SDK | `getDeviceData()`; configure `openApiCredential` during initialization |

### 6.2 Initialization and Binding

> [!TIP]
> When calling `TagSdk.initialize()`, set `customerBindingHandler` in `TagSdkConfig`.

```kotlin
val bindingHandler = CustomerBindingHandler { request, completion ->
    val info = request.bindingInfo

    // Use the App's existing login session and network layer to call your backend.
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

// Always check the initialization error returned by initialize().
val initializationError = TagSdk.initialize(
    applicationContext,
    TagSdkConfig(
        integrationMode = TagIntegrationMode.CUSTOMER_MANAGED,
        // Set your CustomerBindingHandler implementation.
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

### 6.3 Save and Restore a Device Key

During binding, the customer backend must record the relationship between the current user and the complete `primaryDeviceKey.deviceKey`.

Restore the saved value as a `TagDeviceKey` when calling the SDK:

```kotlin
val deviceKey = TagDeviceKey(savedDeviceKey)
```

Do not modify, truncate, or concatenate a Device Key.

### 6.4 Query Location Data

Configure the provided `apiKey` and `apiSecret` during initialization. Construct a `TagDeviceKey` from the primary Key stored by your backend, then call the SDK. The server aggregates the location data of all Keys associated with the submitted primary Key:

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

## 7. Logs and Troubleshooting

### 7.1 Log Switch

Logging is enabled by default. To disable it during initialization:

```kotlin
TagSdkConfig(
    integrationMode = TagIntegrationMode.OFFICIAL,
    logEnabled = false
)
```

To change it at runtime:

```kotlin
TagSdk.setLogEnabled(true)
TagSdk.setLogEnabled(false)
```

This switch controls SDK logging.

### 7.2 File Logs and Export

Log files are retained for five days and can be exported through the following API.

The SDK automatically hides account credentials, complete Device Keys, location information, network addresses, and other sensitive content. Bluetooth responses containing Device Keys retain only a redacted summary in exported logs.

```kotlin
TagSdk.exportLogs(object : TagCallback<TagLogArchive> {
    override fun onSuccess(data: TagLogArchive) {
        // data.filePath is the temporary ZIP file generated by the SDK.
        shareZipFile(data.filePath)
    }

    override fun onFailure(error: TagError) {
        showError(error.code, error.message)
    }
})
```

`TagLogArchive` fields:

| Field | Description |
| --- | --- |
| `filePath` | Absolute path to the ZIP file |
| `fileSizeBytes` | File size |
| `createdAtMs` | Creation time as a UTC Unix timestamp in milliseconds |

Use your existing upload process or `FileProvider` to share the exported ZIP file.

## 8. Error Handling

All asynchronous errors are returned as `TagError`:

| Field | Description |
| --- | --- |
| `code` | Stable string error code; use this field for business decisions |
| `message` | Diagnostic description; do not use it for business branching |
| `serverCode` | Optional server business code |
| `platformCause` | Optional Android exception for diagnostics only |

Public error codes:

| Error code | Description | Error code | Description |
| --- | --- | --- | --- |
| `notInitialized` | The SDK has not been initialized | `sdkAlreadyInitialized` | The SDK is already initialized; do not initialize it again |
| `invalidArgument` | An argument or configuration is invalid | `featureNotAvailable` | The current platform or SDK version does not support this feature |
| `bluetoothUnavailable` | Bluetooth is unsupported or disabled | `permissionDenied` | The App has not obtained the required Bluetooth permission |
| `scanAlreadyRunning` | A scan is already running | `scanFailed` | Bluetooth scanning failed to start or stopped with an error |
| `connectionFailed` | Failed to connect to the device | `connectionTimeout` | Timed out while connecting to the device |
| `serviceDiscoveryFailed` | Device service discovery failed | `notifyEnableFailed` | Failed to enable device notifications |
| `gattWriteFailed` | Failed to send data | `commandTimeout` | Timed out while waiting for a device response |
| `disconnected` | The device disconnected unexpectedly during the operation | `sdkReleased` | The current operation ended because the SDK was released |
| `frameFormatError` | The device returned malformed data | `payloadTooLarge` | The device response payload exceeded the limit |
| `checksumError` | Device response checksum validation failed | `responseMismatch` | The device response does not match the current operation |
| `unknownResponse` | An unrecognized device response was received | `deviceRejected` | The device rejected the current operation |
| `keyMissing` | A Device Key could not be obtained from the device | `bindingUnsupported` | Reserved error code; V1 devices are now supported |
| `alreadyBound` | The device is already bound to the current account |  |  |
| `customerManagedOperation` | This operation must be handled by the customer-managed user system | `customerBindingHandlerMissing` | The customer binding handler is not configured |
| `customerBindingRejected` | The customer-managed user system rejected the binding | `customerBindingTimeout` | Timed out while waiting for the customer-managed binding result |
| `openApiCredentialMissing` | The Open API credentials are missing or invalid | `openApiDeviceKeyUnsupported` | The current Device Key is not supported by the Open API |
| `networkError` | The network request failed | `authenticationFailed` | The login session expired or authentication failed |
| `serverError` | The server rejected the request or returned invalid data | `logExportFailed` | Log export failed |

When an official user binds a device that is already owned by the current account, the SDK checks the device list. If an item with the same `primaryDeviceKey` exists, the SDK disconnects and returns `alreadyBound` without sending a binding result command to the device. Other server rejections return `serverError`. Use `message` for the specific description and `serverCode` only for troubleshooting.

In `CUSTOMER_MANAGED` mode, detect repeated binding in `CustomerBindingHandler`. If the same user-device relationship already exists, return `approved()` directly.

Recommended centralized handling:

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

Use `error.code` for business decisions.

## 9. SDK Revision History

**V1_0930** (2026.09.30)

- Added V1 device binding support

**V1_0828** (2026.08.28)

- Basic Tag features
