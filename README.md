# Météo Castellar (application Android)

Application Android native en Kotlin pour la station Ecowitt GW1100A de Castellar.

## Fonctionnalités de la version 1.1.0

- Connexion comme dans l'application Énergie : identifiants API saisis au premier lancement, puis ouverture automatique.
- Identifiants conservés dans `EncryptedSharedPreferences` et effacés à la déconnexion.
- Cinq sections avec menu inférieur : Température, Pluie, Vent, Pression et Soleil + UV.
- Animations natives dessinées avec `Canvas` et `ValueAnimator`, sans WebView.
- Pluie : nuage seul lorsque l’intensité est nulle, gouttes uniquement lorsqu’il pleut.
- Vent : éolienne immobile lorsque le vent est nul.
- Soleil + UV : lune affichée lorsque l’indice UV est nul.
- Horodatage de mise à jour affiché en bas des sections ; les erreurs restent affichées en haut.
- Vent actualisé toutes les 5 secondes et autres mesures toutes les 30 secondes lorsque l'application est visible.
- Actualisation manuelle par glissement vers le bas.
- Arrêt des appels et des animations en arrière-plan.
- Dernier relevé local affiché au maximum 30 minutes hors réseau, avec horodatage.
- Thème système par défaut et réglage Auto / Clair / Sombre dans Paramètres.
- Réduction ou désactivation des animations dans Paramètres.
- Distribution par APK direct via GitHub Actions.

Notifications et widget sont prévus après la version 1.0.

## API requise

L'application appelle :

`POST https://meteomaison.willy.re/home_assistant/meteo/api_mobile.php`

Corps JSON : `{"groupe":"tout"}`, `{"groupe":"vent"}` ou `{"groupe":"autres"}`.

Authentification Basic dans `Authorization` et `X-Auth-Mobile`.

**L'API mobile Météo est déployée et validée depuis le 2026-12-30.** L'application utilise les identifiants Météo dédiés et affiche les mesures réelles de la station.

L'application ne se connecte jamais directement à MariaDB et ne contient aucune clé interne.

## Structure

- `LoginActivity` : connexion et ouverture automatique.
- `MainActivity` : barre supérieure et navigation inférieure.
- `MeteoSectionFragment` : fragment commun aux cinq sections.
- `MeteoCanvasView` : cartes, capteurs et animations natives.
- `MainViewModel` : fusion des groupes, actualisations et état réseau.
- `Api.kt` : appel HTTPS et parsing de la réponse.
- `Prefs.kt` : identifiants chiffrés, préférences et cache de 30 minutes.
- `SettingsActivity` : thème, animations, test de connexion et déconnexion.

## Validation du 2026-12-30

- APK de debug installé sur le téléphone.
- Connexion avec les identifiants Météo dédiés validée.
- Cinq sections vérifiées avec de vraies mesures.
- Correction du `Bundle` dans `MeteoSectionFragment` : commit `badc553cc853b83f91dbb60d443c5dd6af7dfcf7`.
- API, Apache et bypass Cloudflare validés avec l'application.

## Compilation avec GitHub Actions

Le workflow `.github/workflows/apk.yml` installe le SDK Android 36, Java 17 et Gradle 8.11.1, puis exécute les tests et le lint.

Sans secrets de signature, il produit l'artefact de debug `appli-meteo-debug-apk`. Avec les secrets, il produit aussi l'APK release signé `appli-meteo-apk`.

Le `versionCode` est calculé automatiquement à partir du numéro du build GitHub, afin que chaque nouvelle version soit acceptée par Android.

### Signature persistante pour les mises à jour sans réinstallation

1. Dans Actions, exécuter une fois le workflow manuel **Générer la clé Météo une seule fois**.
2. Télécharger l'artefact sensible `meteo-signature-a-configurer`.
3. Dans **Settings → Secrets and variables → Actions**, créer les quatre secrets avec les valeurs du fichier `signature.txt` :
   - `METEO_KEYSTORE_BASE64` ;
   - `METEO_KEYSTORE_PASSWORD` ;
   - `METEO_KEY_ALIAS` ;
   - `METEO_KEY_PASSWORD`.
4. Supprimer l'artefact GitHub et le fichier local `signature.txt` après configuration.
5. Relancer **Construire l'APK**. La première installation signée avec cette nouvelle clé peut nécessiter de désinstaller l'ancien debug. Les builds suivants réutilisent la même clé et pourront être installés par-dessus.

Le workflow utilise `setup-gradle`, comme les applications Énergie et Trajets. Un Gradle Wrapper pourra être ajouté lors d'une prochaine ouverture du projet dans Android Studio.

Ne jamais committer le keystore, `cle.b64`, `signature.txt`, les mots de passe ou `local.properties`.

## Périmètre ultérieur

- Notifications.
- Widget d'écran d'accueil.
- Historique et graphiques.
- Archives et synthèses.
