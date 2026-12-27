import 'package:flutter/material.dart';
import 'package:iuea_library/core/constants/app_art.dart';
import 'package:iuea_library/core/constants/app_icons.dart';
import 'package:flutter_dotenv/flutter_dotenv.dart';
import 'package:go_router/go_router.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:provider/provider.dart';
import '../../providers/auth_provider.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_text_styles.dart';
import 'auth_widgets.dart';

final _googleSignIn = GoogleSignIn(
  scopes:         ['email', 'profile'],
  // serverClientId is required on Android to obtain an idToken
  serverClientId: dotenv.env['GOOGLE_CLIENT_ID'],
);

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key});

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final _formKey   = GlobalKey<FormState>();
  final _emailCtrl = TextEditingController();
  final _passCtrl  = TextEditingController();

  bool _googleLoading = false;

  @override
  void dispose() {
    _emailCtrl.dispose();
    _passCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    final auth   = context.read<AuthProvider>();
    final result = await auth.login(_emailCtrl.text.trim(), _passCtrl.text);
    if (!mounted) return;
    if (result == null) {
      context.go('/home');
    } else if (result.startsWith('verify:')) {
      final email = result.substring(7);
      context.push('/verify-email', extra: {'email': email});
    } else {
      showAuthMessage(context, result);
    }
  }

  Future<void> _googleSignInTap() async {
    setState(() => _googleLoading = true);
    try {
      // disconnect() clears cached credentials — required when changing devices
      try { await _googleSignIn.disconnect(); } catch (_) {}
      try { await _googleSignIn.signOut(); } catch (_) {}
      final account = await _googleSignIn.signIn();
      if (account == null) { setState(() => _googleLoading = false); return; }
      final gAuth   = await account.authentication;
      final idToken = gAuth.idToken;
      if (idToken == null) throw Exception('No ID token from Google.');

      if (!mounted) return;
      final auth   = context.read<AuthProvider>();
      final result = await auth.googleLogin(idToken);
      if (!mounted) return;

      if (result.success) {
        context.go(result.isNewUser ? '/onboarding' : '/home');
      } else {
        showAuthMessage(context, auth.error ?? 'Google sign-in failed.');
      }
    } catch (e) {
      if (!mounted) return;
      final msg = e.toString();
      if (msg.contains('ApiException: 10') || msg.contains('DEVELOPER_ERROR')) {
        showAuthMessage(context,
          'Google sign-in not configured for this device. '
          'Add the SHA-1 fingerprint of this phone to Firebase Console, '
          'or sign in with email and password.');
      } else if (msg.contains('network_error') || msg.contains('SocketException')) {
        showAuthMessage(context, 'No internet connection. Please check your network and try again.');
      } else {
        showAuthMessage(context, 'Google sign-in failed. Please try email sign-in instead.');
      }
    } finally {
      if (mounted) setState(() => _googleLoading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final loading = context.watch<AuthProvider>().isLoading;

    return AuthScaffold(
      ground:   AppColors.violet700,
      disc:     AppColors.violet500,
      ink:      AppColors.white,
      art:      Art.notebook,
      accent:   Art.star,
      title:    'Welcome back',
      subtitle: 'Your books kept your place.',
      children: [
        const Spacer(),
        Form(
          key: _formKey,
          child: Column(children: [
            AuthField(
              controller:    _emailCtrl,
              label:         'Email',
              icon:          AppIcons.email,
              keyboardType:  TextInputType.emailAddress,
              autofillHints: const [AutofillHints.email],
              validator:     validateEmail,
            ),
            AuthField(
              controller:    _passCtrl,
              label:         'Password',
              icon:          AppIcons.lock,
              password:      true,
              autofillHints: const [AutofillHints.password],
              validator:     (v) => (v ?? '').isEmpty ? 'Enter your password' : null,
              onSubmitted:   _submit,
            ),
          ]),
        ),
        Align(
          alignment: Alignment.centerRight,
          child: TextButton(
            onPressed: () => context.push('/forgot-password'),
            child:     const Text('Forgot password?'),
          ),
        ),
        const SizedBox(height: 8),
        AuthButton(label: 'Sign in', loading: loading, onPressed: _submit),
        const SizedBox(height: 12),
        OutlinedButton.icon(
          onPressed: _googleLoading ? null : _googleSignInTap,
          style: OutlinedButton.styleFrom(
            minimumSize:     const Size.fromHeight(58),
            backgroundColor: AppColors.white,
            foregroundColor: AppColors.ink900,
            side:            const BorderSide(color: AppColors.border, width: 1.5),
          ),
          icon:  Image.asset('assets/images/google_logo.png', width: 20, height: 20),
          label: Text('Continue with Google',
            style: AppTextStyles.button.copyWith(fontSize: 16, color: AppColors.ink900)),
        ),
        const Spacer(),
        const SizedBox(height: 16),
        AuthSwitch(
          question: 'New here?',
          action:   'Create an account',
          onTap:    () => context.push('/register'),
        ),
      ],
    );
  }
}
