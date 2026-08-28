package com.mytag.demo

import android.os.Bundle
import com.mytag.demo.databinding.ActivityRegisterBinding
import com.mytag.sdk.TagAccount
import com.mytag.sdk.TagRegisterRequest
import com.mytag.sdk.TagSdk
import com.mytag.sdk.TagCallback
import com.mytag.sdk.TagError

class RegisterActivity : DemoActivity() {
    private lateinit var binding: ActivityRegisterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        bindScreen(binding.root, "Register · ${BuildConfig.CHANNEL_DISPLAY_NAME}")
        binding.registerButton.setOnClickListener { register() }
        binding.backButton.setOnClickListener { finish() }
    }

    private fun register() {
        val user = binding.usernameInput.text.toString().trim()
        val pass = binding.passwordInput.text.toString()
        if (user.isEmpty() || pass.isEmpty()) {
            binding.statusText.text = "Enter username and password"
            return
        }
        if (pass != binding.confirmationInput.text.toString()) {
            binding.statusText.text = "Passwords do not match"
            return
        }
        val initError = DemoSdkController.initialize(this)
        if (initError != null) {
            binding.statusText.text = renderError(initError)
            return
        }
        binding.statusText.text = "Registering…"
        TagSdk.register(TagRegisterRequest(user, pass), object : TagCallback<TagAccount> {
            override fun onSuccess(data: TagAccount) {
                binding.statusText.text = "Registered ${data.username}. Return to login to establish a session."
            }

            override fun onFailure(error: TagError) {
                binding.statusText.text = renderError(error)
            }
        })
    }
}
