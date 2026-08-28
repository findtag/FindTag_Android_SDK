package com.mytag.demo

import android.content.Intent
import android.os.Bundle
import com.mytag.demo.databinding.ActivityLoginBinding
import com.mytag.sdk.TagLoginRequest
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagCallback
import com.mytag.sdk.TagError

class LoginActivity : DemoActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        bindScreen(binding.root, "Tag SDK Demo", showBack = false)
        binding.sdkSubtitle.text =
            "${BuildConfig.CHANNEL_DISPLAY_NAME} · SDK ${TagSdk.getSdkVersion()}"
        binding.loginButton.setOnClickListener { login() }
        binding.registerButton.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    private fun login() {
        val user = binding.usernameInput.text.toString().trim()
        val pass = binding.passwordInput.text.toString()
        if (user.isEmpty() || pass.isEmpty()) {
            binding.statusText.text = "Enter username and password"
            return
        }
        val initError = DemoSdkController.initialize(this)
        if (initError != null) {
            binding.statusText.text = renderError(initError)
            return
        }
        binding.statusText.text = "Logging in…"
        TagSdk.login(TagLoginRequest(user, pass), object : TagCallback<com.mytag.sdk.TagAccount> {
            override fun onSuccess(data: com.mytag.sdk.TagAccount) {
                openHome()
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }

    private fun openHome() {
        startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
