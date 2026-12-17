import 'package:flutter/material.dart';
import 'package:flutter_animate/flutter_animate.dart';
import 'package:provider/provider.dart';
import '../../core/theme.dart';
import '../../core/app_provider.dart';
import '../../core/protection_service.dart';
import '../../core/theme_provider.dart';
import 'pin_lock_screen.dart';

class SplashScreen extends StatefulWidget {
  const SplashScreen({super.key});

  @override
  State<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends State<SplashScreen> {
  @override
  void initState() {
    super.initState();
    _init();
  }

  Future<void> _init() async {
    try {
      await Future.wait([
        context.read<AppProvider>().load().timeout(const Duration(seconds: 4)),
        context.read<ThemeProvider>().load().timeout(const Duration(seconds: 2)),
      ]).timeout(const Duration(seconds: 5));
    } catch (e) {
      debugPrint("Startup load warning/timeout: $e");
    }

    if (!mounted) return;
    await Future.delayed(const Duration(milliseconds: 1000));
    if (mounted) {
      final provider = context.read<AppProvider>();
      final widgetRoute = await ProtectionService.consumeInitialRoute();
      if (!mounted) return;
      if (provider.hasCompletedOnboarding) {
        final targetRoute = (widgetRoute != null && widgetRoute.isNotEmpty) ? widgetRoute : '/dashboard';
        if (provider.hasPin) {
          final navigator = Navigator.of(context);
          navigator.pushReplacement(
            MaterialPageRoute(
              builder: (_) => PinLockScreen(
                onUnlocked: () {
                  navigator.pushReplacementNamed('/dashboard');
                  if (targetRoute != '/dashboard') {
                    navigator.pushNamed(targetRoute);
                  }
                },
              ),
            ),
          );
        } else {
          Navigator.pushReplacementNamed(context, '/dashboard');
          if (targetRoute != '/dashboard') {
            Navigator.pushNamed(context, targetRoute);
          }
        }
      } else {
        Navigator.pushReplacementNamed(context, '/onboarding');
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppColors.background,
      body: Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Container(
              width: 90,
              height: 90,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: AppColors.primary.withOpacity(0.1),
                border: Border.all(color: AppColors.primary.withOpacity(0.4), width: 2),
                boxShadow: [
                  BoxShadow(color: AppColors.primary.withOpacity(0.2), blurRadius: 40, spreadRadius: 10),
                ],
              ),
              child: const Icon(Icons.shield_rounded, color: AppColors.primary, size: 44),
            )
                .animate()
                .scale(duration: 600.ms, curve: Curves.elasticOut)
                .fadeIn(duration: 400.ms),
            const SizedBox(height: 24),
            const Text(
              'Reclaim',
              style: TextStyle(
                color: AppColors.textPrimary,
                fontSize: 36,
                fontWeight: FontWeight.w700,
                letterSpacing: 1.5,
              ),
            )
                .animate()
                .fadeIn(delay: 300.ms, duration: 500.ms)
                .slideY(begin: 0.3, end: 0),
            const SizedBox(height: 8),
            const Text(
              'You are in control.',
              style: TextStyle(color: AppColors.textSecondary, fontSize: 15),
            )
                .animate()
                .fadeIn(delay: 600.ms, duration: 500.ms),
            const SizedBox(height: 60),
            SizedBox(
              width: 28,
              height: 28,
              child: CircularProgressIndicator(
                strokeWidth: 2,
                color: AppColors.primary.withOpacity(0.5),
              ),
            ).animate().fadeIn(delay: 900.ms),
          ],
        ),
      ),
    );
  }
}
