# Publisher tasks before a public application release

Publisher: Er_Mu1. Support: erimu5460@gmail.com.

The source tree now contains an MIT license, original fallback images, English privacy/terms, third-party notices and an in-app legal notice. Local originals and previous archives remain in ignored backup/release folders. Do not upload those old archives as the prepared version.

## Tasks that require the publisher's own accounts

1. The intended public repository is https://github.com/ErMuuuu/centuria-client. Upload only the reviewed source set, retaining its existing public legal documents and commit history.
2. Public copies are available at https://github.com/ErMuuuu/centuria-client/blob/main/PRIVACY.md and https://github.com/ErMuuuu/centuria-client/blob/main/TERMS.md. Keep them consistent with the canonical bundled copies in `docs/legal/`. GitHub Pages or another site is optional.
3. The publisher has confirmed the existing Microsoft application registration and reported saving its logo and public privacy/terms links. Keep the public client ID in `LauncherSettings` aligned with that registration. A public client ID is not a secret; do not place any client secret in this desktop application.
4. Confirm required Xbox/Minecraft service permissions and the Minecraft Game Service application/API review status. An ID in source does not prove approval. The developer cannot inspect or grant that approval from the repository. If approval is pending, describe sign-in as pending rather than advertising a fully working public sign-in build. Do not substitute another launcher's application identity.
5. Confirm that you hold the rights to original/supplied source and the Centuria logo, and that contributor rights are compatible with the declared MIT license. Third-party code is not relicensed by the root MIT file.

Official references:
- https://www.minecraft.net/en-us/eula
- https://www.minecraft.net/en-us/usage-guidelines
- https://learn.microsoft.com/en-us/legal/microsoft-identity-platform/terms-of-use
- https://learn.microsoft.com/en-us/entra/identity-platform/howto-add-terms-of-service-privacy-statement
- https://help.minecraft.net/hc/en-us/articles/16254801392141

## Source vs application packages

Source publication does not itself verify Microsoft's private application approval or make a binary package compliant with every dependency license. A package must include the license/notice files for its actual bundled dependencies and Java runtime. If distributing GPL/LGPL binaries, also supply the corresponding source or a source offer that satisfies their exact license terms; an upstream URL alone is not automatically sufficient. The shared Windows/Linux release includes matching Temurin, OpenJFX and MinecraftAuth source archives next to the platform binaries; see `docs/WINDOWS.md` and `docs/LINUX.md`. Original source publication itself does not distribute dependency binaries. The packaging script rejects an older app-image or the former stock fallback assets. It does not create a new package during development `installDist` builds.

Before distributing a runnable package, test sign-in with your approved application ID and an entitled account on a clean machine; do not publish personal account/test caches. Keep local logs private unless reviewed. No real Microsoft account was used by the automated tests.

Microsoft/Mojang may update their terms. This preparation is not a legal guarantee, a trademark registration, or a grant of rights to Minecraft content. For rights that remain uncertain, obtain the relevant rightsholder's permission or legal advice before distribution.
