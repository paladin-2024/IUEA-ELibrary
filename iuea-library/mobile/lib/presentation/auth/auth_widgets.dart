import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../../core/constants/app_art.dart';
import '../../core/constants/app_colors.dart';
import '../../core/constants/app_icons.dart';
import '../../core/constants/app_spacing.dart';
import '../../core/constants/app_text_styles.dart';

/// Shared frame for sign-in screens: a full-colour scene with 3D art, and the
/// form on a rounded sheet. [ink] must read clearly on [ground].
class AuthScaffold extends StatelessWidget {
  final Color         ground;
  final Color         disc;
  final Color         ink;
  final Art           art;
  final Art           accent;
  final String        title;
  final String        subtitle;
  final VoidCallback? onBack;
  final List<Widget>  children;

  const AuthScaffold({
    super.key,
    required this.ground,
    required this.disc,
    required this.ink,
    required this.art,
    required this.accent,
    required this.title,
    required this.subtitle,
    this.onBack,
    required this.children,
  });

  @override
  Widget build(BuildContext context) => AnnotatedRegion<SystemUiOverlayStyle>(
    value: (ink == AppColors.white ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark)
        .copyWith(statusBarColor: Colors.transparent),
    child: Scaffold(
      backgroundColor: ground,
      body: CustomScrollView(
        physics: const ClampingScrollPhysics(),
        keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
        slivers: [
          SliverToBoxAdapter(child: _scene(context)),
          SliverFillRemaining(
            hasScrollBody: false,
            child: Container(
              decoration: const BoxDecoration(
                color: AppColors.paper,
                borderRadius: BorderRadius.vertical(top: Radius.circular(32)),
              ),
              padding: EdgeInsets.fromLTRB(
                24, 28, 24, 20 + MediaQuery.paddingOf(context).bottom),
              child: AutofillGroup(
                child: Column(
                  // Tall phones: spare room is shared above and below the form.
                  mainAxisAlignment:  MainAxisAlignment.center,
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: children,
                ),
              ),
            ),
          ),
        ],
      ),
    ),
  );

  Widget _scene(BuildContext context) => ClipRect(
    child: Stack(
      children: [
        Positioned(
          right: -70, bottom: -50,
          child: Container(
            width: 300, height: 300,
            decoration: BoxDecoration(color: disc, shape: BoxShape.circle),
          ),
        ),
        Positioned(right: 8, bottom: 16, child: ArtImage(art, size: 184, pop: true)),
        Positioned(right: 158, bottom: 172, child: ArtImage(accent, size: 52, pop: true)),
        SafeArea(
          bottom: false,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(24, 8, 24, 28),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(
                  height: 48,
                  child: onBack == null
                      ? Align(
                          alignment: Alignment.centerLeft,
                          child: Row(mainAxisSize: MainAxisSize.min, children: [
                            Image.asset(
                              ink == AppColors.white
                                  ? 'assets/images/usomi_mark_light.png'
                                  : 'assets/images/usomi_mark.png',
                              width: 32, height: 32, excludeFromSemantics: true,
                            ),
                            const SizedBox(width: 10),
                            Text('usomi', style: AppTextStyles.h2.copyWith(color: ink, fontSize: 20)),
                          ]),
                        )
                      : Transform.translate(
                          offset: const Offset(-12, 0),
                          child: IconButton(
                            tooltip:   'Back',
                            onPressed: onBack,
                            icon:      Icon(AppIcons.arrowBack, color: ink),
                          ),
                        ),
                ),
                // Tall phones give the scene a fuller share instead of leaving a gap below the form.
                SizedBox(height: math.max(36, MediaQuery.sizeOf(context).height * 0.3 - 150)),
                FractionallySizedBox(
                  widthFactor: 0.56,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(title, style: AppTextStyles.h1.copyWith(color: ink, fontSize: 25)),
                      const SizedBox(height: 8),
                      Text(subtitle, style: AppTextStyles.body.copyWith(color: ink, height: 1.4)),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ],
    ),
  );
}

/// Labelled text field; password fields carry their own show/hide button.
class AuthField extends StatefulWidget {
  final TextEditingController      controller;
  final String                     label;
  final IconData                   icon;
  final bool                       password;
  final String?                    helper;
  final TextInputType?             keyboardType;
  final TextCapitalization         capitalization;
  final Iterable<String>?          autofillHints;
  final FormFieldValidator<String>? validator;
  final VoidCallback?              onSubmitted; // null: moves to the next field

  const AuthField({
    super.key,
    required this.controller,
    required this.label,
    required this.icon,
    this.password       = false,
    this.helper,
    this.keyboardType,
    this.capitalization = TextCapitalization.none,
    this.autofillHints,
    this.validator,
    this.onSubmitted,
  });

  @override
  State<AuthField> createState() => _AuthFieldState();
}

class _AuthFieldState extends State<AuthField> {
  bool _hidden = true;

  OutlineInputBorder _border(Color c, [double w = 1.5]) => OutlineInputBorder(
    borderRadius: BorderRadius.circular(AppRadius.xl),
    borderSide:   BorderSide(color: c, width: w),
  );

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 14),
    child: TextFormField(
      controller:         widget.controller,
      obscureText:        widget.password && _hidden,
      autocorrect:        false,
      enableSuggestions:  !widget.password,
      keyboardType:       widget.keyboardType,
      textCapitalization: widget.capitalization,
      autofillHints:      widget.autofillHints,
      autovalidateMode:   AutovalidateMode.onUserInteraction,
      validator:          widget.validator,
      textInputAction:    widget.onSubmitted == null ? TextInputAction.next : TextInputAction.done,
      onFieldSubmitted:   widget.onSubmitted == null ? null : (_) => widget.onSubmitted!(),
      style:              AppTextStyles.body.copyWith(fontSize: 16, fontWeight: FontWeight.w500),
      decoration: InputDecoration(
        labelText:      widget.label,
        helperText:     widget.helper,
        contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 19),
        prefixIcon: Padding(
          padding: const EdgeInsets.only(left: 16, right: 10),
          child:   Icon(widget.icon, size: 22, color: AppColors.primary),
        ),
        suffixIcon: widget.password
            ? IconButton(
                tooltip:   _hidden ? 'Show password' : 'Hide password',
                onPressed: () => setState(() => _hidden = !_hidden),
                icon: Icon(_hidden ? AppIcons.eyeOn : AppIcons.eyeOff,
                  size: 22, color: AppColors.textHint),
              )
            : null,
        border:             _border(AppColors.border),
        enabledBorder:      _border(AppColors.border),
        focusedBorder:      _border(AppColors.primary, 2),
        errorBorder:        _border(AppColors.error),
        focusedErrorBorder: _border(AppColors.error, 2),
      ),
    ),
  );
}

/// Six-digit code: one real field behind six boxes, so paste and SMS/email autofill work.
class CodeField extends StatefulWidget {
  final TextEditingController controller;
  final VoidCallback?         onComplete;
  const CodeField({super.key, required this.controller, this.onComplete});

  @override
  State<CodeField> createState() => _CodeFieldState();
}

class _CodeFieldState extends State<CodeField> {
  final _focus = FocusNode();

  @override
  void initState() {
    super.initState();
    _focus.addListener(_refresh);
    widget.controller.addListener(_refresh);
  }

  @override
  void dispose() {
    widget.controller.removeListener(_refresh);
    _focus.dispose();
    super.dispose();
  }

  void _refresh() => setState(() {});

  @override
  Widget build(BuildContext context) {
    final code = widget.controller.text;
    return Stack(
      children: [
        ExcludeSemantics(
          child: Row(
            children: List.generate(6, (i) {
              final active = _focus.hasFocus && i == code.length.clamp(0, 5);
              final filled = i < code.length;
              return Expanded(
                child: Container(
                  height:    62,
                  margin:    EdgeInsets.only(right: i == 5 ? 0 : 8),
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    color: filled ? AppColors.violet100 : AppColors.white,
                    borderRadius: BorderRadius.circular(AppRadius.lg),
                    border: Border.all(
                      color: active || filled ? AppColors.primary : AppColors.border,
                      width: active ? 2.5 : 1.5,
                    ),
                  ),
                  child: Text(filled ? code[i] : '',
                    style: AppTextStyles.h1.copyWith(color: AppColors.primary)),
                ),
              );
            }),
          ),
        ),
        Positioned.fill(
          child: Opacity(
            opacity: 0,
            alwaysIncludeSemantics: true,
            child: TextField(
              controller:      widget.controller,
              focusNode:       _focus,
              autofocus:       true,
              showCursor:      false,
              keyboardType:    TextInputType.number,
              autofillHints:   const [AutofillHints.oneTimeCode],
              inputFormatters: [
                FilteringTextInputFormatter.digitsOnly,
                LengthLimitingTextInputFormatter(6),
              ],
              decoration: const InputDecoration(labelText: 'Six-digit code'),
              onChanged: (v) { if (v.length == 6) widget.onComplete?.call(); },
            ),
          ),
        ),
      ],
    );
  }
}

class AuthButton extends StatelessWidget {
  final String        label;
  final bool          loading;
  final VoidCallback? onPressed;
  const AuthButton({super.key, required this.label, this.loading = false, required this.onPressed});

  @override
  Widget build(BuildContext context) => ElevatedButton(
    onPressed: loading ? null : onPressed,
    style:     ElevatedButton.styleFrom(minimumSize: const Size.fromHeight(58)),
    child: loading
        ? const SizedBox.square(
            dimension: 22,
            child: CircularProgressIndicator(strokeWidth: 2.5, semanticsLabel: 'Please wait'))
        : Text(label, style: AppTextStyles.button.copyWith(fontSize: 16)),
  );
}

/// "New here?  Create an account"
class AuthSwitch extends StatelessWidget {
  final String       question;
  final String       action;
  final VoidCallback onTap;
  const AuthSwitch({super.key, required this.question, required this.action, required this.onTap});

  @override
  Widget build(BuildContext context) => TextButton(
    onPressed: onTap,
    style: TextButton.styleFrom(minimumSize: const Size.fromHeight(48)),
    child: Text.rich(TextSpan(
      text:  '$question  ',
      style: AppTextStyles.body,
      children: [
        TextSpan(text: action,
          style: const TextStyle(color: AppColors.primary, fontWeight: FontWeight.w700)),
      ],
    )),
  );
}

String? validateEmail(String? v) =>
    RegExp(r'^\S+@\S+\.\S+$').hasMatch(v?.trim() ?? '') ? null : 'Enter a valid email address';

String? validateNewPassword(String? v) =>
    (v?.length ?? 0) < 8 ? 'Use at least 8 characters' : null;

void showAuthMessage(BuildContext context, String message, {bool error = true}) =>
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(
        content:         Text(message, style: AppTextStyles.body.copyWith(color: AppColors.white)),
        backgroundColor: error ? AppColors.error : AppColors.ink900,
        behavior:        SnackBarBehavior.floating,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(AppRadius.lg)),
      ));
