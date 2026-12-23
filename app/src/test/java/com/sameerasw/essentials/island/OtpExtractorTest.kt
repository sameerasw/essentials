package com.sameerasw.essentials.island

import com.sameerasw.essentials.island.plugins.notifications.OtpExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {
    private fun code(text: String) = OtpExtractor.extract(text)

    @Test
    fun findsCommonEnglishCodes() {
        assertEquals("482913", code("G-482913 is your Google verification code."))
        assertEquals("482913", code("Your WhatsApp code: 482-913. Don't share this code with others"))
        assertEquals("482913", code("Your Uber code is 482 913. Never share this code."))
        assertEquals("4829", code("Use 4829 as your one-time passcode"))
        assertEquals("48291374", code("Microsoft account security code: 48291374"))
        assertEquals("AB12CD", code("Your login code is AB12CD"))
        assertEquals("482913", code("482913 is your Instagram code. Don't share it."))
    }

    @Test
    fun findsSpanishAndPortugueseCodes() {
        assertEquals("482913", code("Tu código de verificación es 482913"))
        assertEquals("739104", code("BBVA: Tu clave de operación es 739104. No la compartas."))
        assertEquals("1234", code("Tu codigo OTP es 1234"))
        assertEquals("552190", code("Seu código de verificação é 552190"))
    }

    @Test
    fun picksCodeOverOtherNumbers() {
        assertEquals("482913", code("Code 482913 for your card ending in 1234"))
        assertEquals("739104", code("Your code is 739104. Purchase of $1,250.00 at Amazon"))
        assertEquals("903311", code("Pedido 12345678: tu código de entrega es 903311"))
        assertEquals("2024", code("Your PIN code 2024"))
    }

    @Test
    fun findsDomainBoundAndShortCodes() {
        assertEquals("123456", code("Your Apple Account code is: 123456. Don't share it with anyone.\n\n@apple.com #123456 %apple.com"))
        assertEquals("847261", code("847261 is your login code\n\n@example.com #847261"))
        assertEquals("FR4NC", code("Your Steam Guard code is FR4NC"))
        assertEquals("X7K2", code("Your verification code: X7K2"))
        assertEquals("592013", code("Tu token de acceso es 592013"))
        assertEquals("4821", code("Tu NIP dinámico es 4821"))
        assertEquals("482913", code("<#> Your App verification code is: 482913 FA+9qCX9VSu"))
    }

    @Test
    fun findsCodesInEmailNotifications() {
        assertEquals("639201", code("Your Slack confirmation code\nConfirm your email address. Your confirmation code is below — enter it in your browser window. 639201"))
        assertEquals("481920", code("481920 is your Microsoft account verification code"))
        assertEquals("773810", code("Verify your sign-in\nHi Isaac, use this code to finish signing in: 773810. It expires in 10 minutes. © 2026 Example Inc."))
        assertNull(code("Your receipt from Example\nThanks for your order 2026-1043. Total $54.20. Use promo code SAVE10 next time"))
    }

    @Test
    fun ignoresMessagesWithoutCodes() {
        assertNull(code("Your order #123456 has shipped"))
        assertNull(code("You paid $1234 to Maria"))
        assertNull(code("Meeting moved to 2026, see you there"))
        assertNull(code("Hey, call me at 5551234567"))
        assertNull(code("Code review at 14:30 in room 4"))
        assertNull(code("The code for 2026 changed"))
        assertNull(code("Tu pedido 98765432 está en camino"))
        assertNull(code(""))
    }

    @Test
    fun ignoresAmountsAndDecimalsNearKeywords() {
        assertNull(code("Promo code applied: you saved 1,500.00"))
        assertNull(code("Verification of payment MXN 4500 completed"))
        assertNull(code("Your code discount is 15%"))
        assertNull(code("Do not share your OTP. Txn of 4500 INR on card XX12 at Amazon"))
        assertNull(code("Your code: pay 4500 pesos before Friday"))
        assertEquals("739104", code("OTP 739104 for txn of 4500 INR on card XX12"))
    }

    @Test
    fun ignoresNumbersInsideLinks() {
        assertNull(code("Verify your invite: https://meet.example.com/j/39863700"))
        assertNull(code("Join the call\nhttps://zoom.us/j/39863700?pwd=AB12CD"))
        assertNull(code("Join by phone, PIN in tel.meet/abc-defg-hij?pin=39863700"))
        assertNull(code("Use this link to verify www.example.com/39863700"))
        assertEquals("482913", code("Your code is 482913. Or open https://example.com/verify/77120455"))
        assertEquals("482913", code("https://example.com/verify/77120455\n482913 is your code"))
    }

    @Test
    fun ignoresMeetingDialInNumbers() {
        assertNull(code("Invitation: POS Wrapped 2026 @ Wed Dec 23, 2026 12pm\nJoin by phone\n(MX) +52 55 3986 3700\nPIN: 398 637 001#"))
        assertNull(code("Join by phone +1 (555) 372-8396 PIN: 398637001#"))
        assertNull(code("Meeting ID: 863 9863 7000, no passcode"))
        assertEquals("482913", code("Sent to +15551234567. 482913 is your code"))
        assertEquals("482913", code("+15551234567 482913 is your code"))
    }

    @Test
    fun ignoresNonOtpCodePhrases() {
        assertNull(code("Error code 5003 while syncing"))
        assertNull(code("Zip code 85001 delivery update"))
        assertNull(code("Postal code: 85001"))
        assertNull(code("Código postal 85000"))
        assertNull(code("Código de error 5003"))
        assertNull(code("Your promo code is SAVE20"))
        assertEquals("482913", code("Error code 5003. Your verification code is 482913"))
    }

    @Test
    fun ignoresIdentifiersDiscountsAndDialInPins() {
        assertNull(code("Verify your payment. Transaction 48291374 completed"))
        assertNull(code("Verify your payment. Transaction ID: 48291374"))
        assertNull(code("Case 482913: we need verification documents"))
        assertNull(code("Your package 48291374 needs a delivery code"))
        assertNull(code("Build 48213 failed: code signing error"))
        assertNull(code("PR 21920: fix verification flow"))
        assertNull(code("Use code SAVE20 for 20% off"))
        assertNull(code("Usa el código AHORRA20 y obtén descuento"))
        assertNull(code("Join by phone PIN: 39863700#"))
    }

    @Test
    fun keepsCodesBesideDiscountsCaseAndHash() {
        assertEquals("482913", code("Your verification code is 482913 - get 10% off your next order"))
        assertEquals("482913", code("Your OTP 482913 unlocks your discount"))
        assertEquals("482913", code("Use code 482913 to claim your discount"))
        assertEquals("482913", code("In any case 482913 is your verification code"))
        assertEquals("482913", code("Your code is 482913#"))
        assertEquals("482913", code("Enter 482913# to verify"))
    }

    @Test
    fun keepsRealCodesNearFilteredWords() {
        assertEquals("482913", code("Your OTP for this transaction is 482913"))
        assertEquals("482913", code("Transaction code: 482913"))
        assertEquals("482913", code("Just in case, your code is 482913"))
        assertEquals("482913", code("Use code 482913 to turn off 2FA"))
        assertEquals("4821", code("Your package pickup code is 4821"))
    }

    @Test
    fun ignoresFrenchItalianAndPortugueseNonOtpCodes() {
        assertNull(code("Code postal 75001"))
        assertNull(code("Code erreur 5003"))
        assertNull(code("Code d'erreur : 5003"))
        assertNull(code("Votre code de réduction : ETE20"))
        assertNull(code("Codice postale 20121"))
        assertNull(code("Codice di errore 5003"))
        assertNull(code("Codice sconto ESTATE20"))
        assertNull(code("Código de erro 5003"))
        assertNull(code("Código de desconto VERAO20"))
        assertNull(code("Código de descuento VERANO20"))
        assertNull(code("Use o código VERAO20 e ganhe desconto"))
        assertNull(code("Verifique o código da transação 48291374"))
        assertNull(code("Codice di consegna per il pacco 48291374"))
    }

    @Test
    fun keepsFrenchItalianAndPortugueseCodes() {
        assertEquals("482913", code("Votre code de vérification est 482913"))
        assertEquals("482913", code("Il tuo codice di verifica è 482913"))
        assertEquals("482913", code("Seu código de verificação é 482913"))
        assertEquals("482913", code("O código da sua transação é 482913"))
        assertEquals("482913", code("Code erreur 5003. Votre code de vérification est 482913"))
    }

    @Test
    fun domainBoundNeedsADigit() {
        assertNull(code("Ping alex@acme.com #engineering before the code freeze"))
    }
}
