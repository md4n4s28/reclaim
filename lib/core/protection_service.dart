import 'package:flutter/services.dart';

/// Unified service for all native protection methods:
/// VPN blocking, device admin, accessibility/browser protection, and blocklist sync.
class ProtectionService {
  static const _vpnChannel = MethodChannel('com.reclaim.app/vpn');
  static const _adminChannel = MethodChannel('com.reclaim.app/admin');
  static const _protectionChannel = MethodChannel('com.reclaim.app/protection');

  // ──────────────────── VPN Methods ────────────────────

  /// Starts the local VPN service for DNS-level blocking.
  /// Returns `true` on success, or `false` if a permission dialog was shown / error occurred.
  static Future<bool> startVpn() async {
    try {
      final result = await _vpnChannel.invokeMethod<bool>('startVpn');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Stops the VPN service.
  static Future<bool> stopVpn() async {
    try {
      final result = await _vpnChannel.invokeMethod<bool>('stopVpn');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Checks whether the VPN service is currently running.
  static Future<bool> isVpnRunning() async {
    try {
      final result = await _vpnChannel.invokeMethod<bool>('isVpnRunning');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  // ──────────────────── Admin Methods ────────────────────

  /// Check if device admin is active.
  static Future<bool> isAdminActive() async {
    try {
      final result = await _adminChannel.invokeMethod<bool>('isAdminActive');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Request device admin privileges.
  static Future<bool> requestAdminPrivileges() async {
    try {
      final result = await _adminChannel.invokeMethod<bool>('requestAdmin');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Lock app from uninstallation.
  static Future<void> lockApp() async {
    try {
      await _adminChannel.invokeMethod('lockApp');
    } catch (e) {
      // Handle error silently
    }
  }

  // ──────────────────── Protection Methods ────────────────────

  /// Sends the full domain blocklist to the native side for the VPN / accessibility service.
  static Future<bool> syncBlocklist(List<String> sites) async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>(
        'syncBlocklist',
        {'sites': sites},
      );
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Sends the blocked package list to the native side for the accessibility service.
  static Future<bool> syncBlockedPackages(List<String> packages) async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>(
        'syncBlockedPackages',
        {'packages': packages},
      );
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Sends the custom DNS list to the native side for the VPN service.
  static Future<bool> syncDnsList(List<String> dns) async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>(
        'syncDnsList',
        {'dns': dns},
      );
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Checks whether the accessibility service is enabled in system settings.
  static Future<bool> isAccessibilityEnabled() async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>('isAccessibilityEnabled');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Attempts automatic Accessibility restore if WRITE_SECURE_SETTINGS was granted via ADB.
  static Future<bool> tryAutoRestoreAccessibility() async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>('tryAutoRestoreAccessibility');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Checks whether WRITE_SECURE_SETTINGS permission is granted for silent auto-restore.
  static Future<bool> hasAutoRestorePermission() async {
    try {
      final result = await _protectionChannel.invokeMethod<bool>('hasAutoRestorePermission');
      return result ?? false;
    } catch (e) {
      return false;
    }
  }

  /// Opens the device accessibility settings so the user can enable the service.
  static Future<void> openAccessibilitySettings() async {
    try {
      await _protectionChannel.invokeMethod('openAccessibilitySettings');
    } catch (e) {
      // Handle error silently
    }
  }

  /// Fetch list of all user launchable applications installed on the phone.
  static Future<List<Map<String, String>>> getInstalledApps() async {
    try {
      final List<dynamic>? result = await _protectionChannel.invokeMethod<List<dynamic>>('getInstalledApps');
      if (result == null) return [];
      return result.map((item) {
        final map = Map<String, dynamic>.from(item as Map);
        return {
          "packageName": map["packageName"]?.toString() ?? "",
          "appName": map["appName"]?.toString() ?? ""
        };
      }).toList();
    } catch (e) {
      return [];
    }
  }

  /// Opens the device Private DNS settings (Android 9+).
  static Future<void> openPrivateDnsSettings() async {
    try {
      await _protectionChannel.invokeMethod('openPrivateDnsSettings');
    } catch (e) {
      // Handle error silently
    }
  }

  /// Consumes a pending route sent by an Android Home Screen Widget tap.
  static Future<String?> consumeInitialRoute() async {
    try {
      return await _protectionChannel.invokeMethod<String>('consumeInitialRoute');
    } catch (e) {
      return null;
    }
  }

  /// Triggers an immediate sync & refresh of all Android home screen widgets.
  static Future<void> updateWidget({
    DateTime? streakStartTime,
    DateTime? installDate,
    List<DateTime> relapses = const [],
    int urgesResisted = 0,
    int blockedAttemptsToday = 0,
    int focusTimeSavedMinutes = 0,
  }) async {
    try {
      final relapseDayKeys = relapses
          .map((d) =>
              '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}')
          .toSet()
          .toList();
      await _protectionChannel.invokeMethod('updateWidget', {
        'streakStartMs': streakStartTime?.millisecondsSinceEpoch ?? 0,
        'installMs': installDate?.millisecondsSinceEpoch ?? 0,
        'relapseDays': relapseDayKeys,
        'urges': urgesResisted,
        'blockedToday': blockedAttemptsToday,
        'focusSavedMinutes': focusTimeSavedMinutes,
      });
    } catch (e) {
      // Silently ignore if widget is not installed
    }
  }

  // ── Usage Stats ──
  static const _usageChannel = MethodChannel('com.reclaim.app/usage');

  static Future<bool> checkUsagePermission() async {
    try {
      return await _usageChannel.invokeMethod<bool>('checkUsagePermission') ?? false;
    } catch (e) {
      return false;
    }
  }

  static Future<void> requestUsagePermission() async {
    try {
      await _usageChannel.invokeMethod('requestUsagePermission');
    } catch (e) {
      // Ignore
    }
  }

  static Future<Map<String, int>> getDailyUsage() async {
    try {
      final Map<dynamic, dynamic>? result = await _usageChannel.invokeMethod<Map<dynamic, dynamic>>('getDailyUsage');
      if (result == null) return {};
      return result.map((key, value) => MapEntry(key.toString(), value as int));
    } catch (e) {
      return {};
    }
  }
}
