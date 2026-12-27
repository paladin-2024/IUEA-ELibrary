import 'dart:async';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../providers/auth_provider.dart';
import 'auth_widgets.dart';

class OtpVerificationScreen extends StatefulWidget {
  final String email;
  const OtpVerificationScreen({super.key, required this.email});

  @override
  State<OtpVerificationScreen> createState() => _OtpVerificationScreenState();
}

class _OtpVerificationScreenState extends State<OtpVerificationScreen> {
  final _codeCtrl = TextEditingController();
  bool   _loading  = false;
  int    _cooldown = 60; // seconds before another code can be sent
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _startCooldown();
  }

  @override
  void dispose() {
    _timer?.cancel();
    _codeCtrl.dispose();
    super.dispose();
  }

  void _startCooldown() {
    _timer?.cancel();
    setState(() => _cooldown = 60);
    _timer = Timer.periodic(const Duration(seconds: 1), (t) {
      setState(() => _cooldown--);
      if (_cooldown == 0) t.cancel();
    });
  }

  Future<void> _submit() async {
    if (_loading) return;
    if (_codeCtrl.text.length < 6) {
      showAuthMessage(context, 'Enter all six digits.');
      return;
    }
    setState(() => _loading = true);
    final auth = context.read<AuthProvider>();
    final ok   = await auth.verifyEmail(widget.email, _codeCtrl.text);
    if (!mounted) return;
    setState(() => _loading = false);
    if (ok) {
      context.go('/home');
    } else {
      _codeCtrl.clear();
      showAuthMessage(context, auth.error ?? 'That code is wrong or has expired.');
    }
  }

  Future<void> _resend() async {
    final sent = await context.read<AuthProvider>().resendOtp(widget.email);
    if (!mounted) return;
    if (sent) _startCooldown();
    showAuthMessage(context,
      sent ? 'A new code is on its way.' : 'Could not send a code. Try again.', error: !sent);
  }

  @override
  Widget build(BuildContext context) => AuthScaffold(
    ground:   AppColors.violet700,
    disc:     AppColors.violet500,
    ink:      AppColors.white,
    art:      Art.mail,
    accent:   Art.star,
    title:    'Check your email',
    subtitle: 'We sent a six-digit code to ${widget.email}',
    onBack:   () => context.canPop() ? context.pop() : context.go('/login'),
    children: [
      CodeField(controller: _codeCtrl, onComplete: _submit),
      const SizedBox(height: 24),
      AuthButton(label: 'Verify and start reading', loading: _loading, onPressed: _submit),
      const SizedBox(height: 8),
      TextButton(
        onPressed: _cooldown > 0 ? null : _resend,
        child: Text(_cooldown > 0 ? 'Send another code in ${_cooldown}s' : 'Send another code'),
      ),
    ],
  );
}
