import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import '../../core/constants/api_constants.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_text_styles.dart';
import '../../data/services/api_service.dart';
import 'auth_widgets.dart';

/// Email, then the emailed code plus a new password.
class ForgotPasswordScreen extends StatefulWidget {
  const ForgotPasswordScreen({super.key});

  @override
  State<ForgotPasswordScreen> createState() => _ForgotPasswordScreenState();
}

class _ForgotPasswordScreenState extends State<ForgotPasswordScreen> {
  final _api       = ApiService();
  final _formKey   = GlobalKey<FormState>();
  final _emailCtrl = TextEditingController();
  final _codeCtrl  = TextEditingController();
  final _passCtrl  = TextEditingController();
  bool _loading = false;
  bool _sent    = false;

  @override
  void dispose() {
    _emailCtrl.dispose();
    _codeCtrl.dispose();
    _passCtrl.dispose();
    super.dispose();
  }

  Future<bool> _post(String url, Map<String, String> data) async {
    setState(() => _loading = true);
    try {
      await _api.post(url, data: data);
      return mounted;
    } catch (e) {
      if (mounted) showAuthMessage(context, _api.errorMessage(e));
      return false;
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _sendCode() async {
    if (!_sent && !_formKey.currentState!.validate()) return;
    if (await _post(ApiConstants.authForgotPassword, {'email': _emailCtrl.text.trim()})) {
      // The server answers the same whether or not the account exists.
      if (_sent) showAuthMessage(context, 'A new code is on its way.', error: false);
      setState(() => _sent = true);
    }
  }

  Future<void> _save() async {
    if (_codeCtrl.text.length < 6) {
      showAuthMessage(context, 'Enter the six-digit code from your email.');
      return;
    }
    if (!_formKey.currentState!.validate()) return;
    if (await _post(ApiConstants.authResetPassword, {
      'email':    _emailCtrl.text.trim(),
      'otp':      _codeCtrl.text,
      'password': _passCtrl.text,
    })) {
      showAuthMessage(context, 'Password changed. Sign in with the new one.', error: false);
      context.go('/login');
    }
  }

  @override
  Widget build(BuildContext context) => AuthScaffold(
    key:      ValueKey(_sent),
    ground:   AppColors.teal500,
    disc:     AppColors.teal100,
    ink:      AppColors.ink900,
    art:      _sent ? Art.mail : Art.lock,
    accent:   _sent ? Art.star : Art.bulb,
    title:    _sent ? 'Check your email' : 'Forgot your password?',
    subtitle: _sent
        ? 'If ${_emailCtrl.text.trim()} has an account, a code is there now.'
        : 'It happens. We will email you a code.',
    onBack: () => _sent
        ? setState(() => _sent = false)
        : context.canPop() ? context.pop() : context.go('/login'),
    children: [
      if (_sent) ...[
        CodeField(controller: _codeCtrl),
        const SizedBox(height: 20),
      ],
      Form(
        key: _formKey,
        child: _sent
            ? AuthField(
                key:           const ValueKey('password'),
                controller:    _passCtrl,
                label:         'New password',
                icon:          AppIcons.lock,
                password:      true,
                helper:        'At least 8 characters',
                autofillHints: const [AutofillHints.newPassword],
                validator:     validateNewPassword,
                onSubmitted:   _save,
              )
            : AuthField(
                key:           const ValueKey('email'),
                controller:    _emailCtrl,
                label:         'Email',
                icon:          AppIcons.email,
                keyboardType:  TextInputType.emailAddress,
                autofillHints: const [AutofillHints.email],
                validator:     validateEmail,
                onSubmitted:   _sendCode,
              ),
      ),
      const SizedBox(height: 8),
      AuthButton(
        label:     _sent ? 'Save new password' : 'Email me a code',
        loading:   _loading,
        onPressed: _sent ? _save : _sendCode,
      ),
      if (_sent) ...[
        const SizedBox(height: 8),
        TextButton(
          onPressed: _loading ? null : _sendCode,
          child: const Text('Send another code'),
        ),
        Text('Codes expire after 10 minutes.',
          textAlign: TextAlign.center, style: AppTextStyles.bodySmall),
      ],
    ],
  );
}
