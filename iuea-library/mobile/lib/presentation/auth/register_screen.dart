import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:provider/provider.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_text_styles.dart';
import '../../providers/auth_provider.dart';
import 'auth_widgets.dart';

class RegisterScreen extends StatefulWidget {
  const RegisterScreen({super.key});

  @override
  State<RegisterScreen> createState() => _RegisterScreenState();
}

class _RegisterScreenState extends State<RegisterScreen> {
  final _formKey   = GlobalKey<FormState>();
  final _nameCtrl  = TextEditingController();
  final _emailCtrl = TextEditingController();
  final _passCtrl  = TextEditingController();

  @override
  void dispose() {
    _nameCtrl.dispose();
    _emailCtrl.dispose();
    _passCtrl.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    final email = _emailCtrl.text.trim();
    final error = await context.read<AuthProvider>().register({
      'name':     _nameCtrl.text.trim(),
      'email':    email,
      'password': _passCtrl.text,
    });
    if (!mounted) return;
    if (error == null) {
      context.push('/verify-email', extra: {'email': email});
    } else {
      showAuthMessage(context, error);
    }
  }

  @override
  Widget build(BuildContext context) => AuthScaffold(
    ground:   AppColors.gold500,
    disc:     AppColors.gold300,
    ink:      AppColors.ink900,
    art:      Art.rocket,
    accent:   Art.sun,
    title:    'Start your story',
    subtitle: 'Free books, one minute away.',
    children: [
      const Spacer(),
      Form(
        key: _formKey,
        child: Column(children: [
          AuthField(
            controller:     _nameCtrl,
            label:          'Your name',
            icon:           AppIcons.personOutline,
            capitalization: TextCapitalization.words,
            autofillHints:  const [AutofillHints.name],
            validator: (v) => (v?.trim().length ?? 0) < 2 ? 'Enter your name' : null,
          ),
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
            helper:        'At least 8 characters',
            autofillHints: const [AutofillHints.newPassword],
            validator:     validateNewPassword,
            onSubmitted:   _submit,
          ),
        ]),
      ),
      const SizedBox(height: 10),
      AuthButton(
        label:     'Create account',
        loading:   context.watch<AuthProvider>().isLoading,
        onPressed: _submit,
      ),
      const SizedBox(height: 12),
      Text('By creating an account you agree to the Usomi terms and privacy policy.',
        textAlign: TextAlign.center, style: AppTextStyles.bodySmall),
      const Spacer(),
      const SizedBox(height: 16),
      AuthSwitch(
        question: 'Already a reader?',
        action:   'Sign in',
        onTap:    () => context.canPop() ? context.pop() : context.go('/login'),
      ),
    ],
  );
}
