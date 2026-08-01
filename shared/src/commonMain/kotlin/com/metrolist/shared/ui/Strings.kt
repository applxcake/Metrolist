package com.metrolist.shared.ui

object Strings {
    const val token_login_title = "Advanced sign-in"
    const val token_login_error_parsed_missing_auth = "Parsed cookie is missing SAPISID/APISID. Check your token."
    const val token_login_error_empty_cookie = "Cookie cannot be empty"
    const val token_login_error_missing_auth_cookie = "Cookie is missing SAPISID/APISID auth fields. Make sure you copied the full cookie."
    const val token_login_error_failed = "Login failed: %s"
    const val token_login_sensitive_warning_title = "Sensitive data"
    const val token_login_sensitive_warning = "This token can grant access to your YouTube account. Keep it private."
    const val token_adv_login_description =
        "Use this only if standard YouTube sign-in does not work. Paste a complete InnerTube token to sign in or replace the saved token."
    const val token_login_show_token = "Show token"
    const val token_login_hide_token = "Hide token"
    const val token_login_token_label = "Sign-in token"
    const val token_login_token_placeholder = "Paste your complete token here..."
    const val token_login_sign_in = "Sign in"
    const val back = "Back"
    const val save_changes = "Save changes"

    const val account_picker_title = "Choose a YouTube channel"
    const val account_picker_subtitle = "This Google account has multiple channels. Pick the one you want to use."
    const val account_picker_confirm = "Continue"
}
