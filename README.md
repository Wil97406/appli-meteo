# Météo Castellar (application Android)

Application Android native en Kotlin pour la station Ecowitt GW1100A de Castellar.

## Fonctionnalités de la version 1.2.2

- Connexion comme dans l'application Énergie : identifiants API saisis au premier lancement, puis ouverture automatique.
- Identifiants conservés dans `EncryptedSharedPreferences` et effacés à la déconnexion.
- Cinq sections avec menu inférieur : Température, Pluie, Vent, Pression et Soleil + UV.
- Min et max du jour pour la température, l’humidité et la pression.
- Max du jour pour l’indice UV, le rayonnement et la luminosité.
- Heure de la rafale maximale et direction dominante du vent dans la journée.
- Statistiques du jour actualisées toutes les 5 minutes et conservées dans le cache hors réseau.
- Sections Température, Vent et Pression compactées pour utiliser toute la largeur sans défilement vertical.
- Largeur uniforme dans les cinq sections, avec la section Pression comme référence d’échelle.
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

Corps JSON : `{"groupe":"tout"}`, `{"groupe":"vent"}`, `{"groupe":"autres"}` ou `{"groupe":"stats"}`.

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

La signature persistante a été configurée le 2026-12-30 avec les quatre secrets `METEO_KEYSTORE_BASE64`, `METEO_KEYSTORE_PASSWORD`, `METEO_KEY_ALIAS` et `METEO_KEY_PASSWORD`.

**Ne pas régénérer la clé.** Les builds suivants utilisent les mêmes secrets et le `versionCode` automatique. La première installation avec cette nouvelle clé a pu nécessiter de désinstaller l'ancien debug ; les versions suivantes pourront être installées par-dessus.

L'ancien workflow manuel de génération est archivé dans `_a_supprimer` et ne doit pas être restauré, sauf rotation de clé volontairement décidée.

Le workflow utilise `setup-gradle`, comme les applications Énergie et Trajets. Un Gradle Wrapper pourra être ajouté lors d'une prochaine ouverture du projet dans Android Studio.

Ne jamais committer le keystore, `cle.b64`, `signature.txt`, les mots de passe ou `local.properties`.

## Périmètre ultérieur

- Notifications.
- Widget d'écran d'accueil.
- Historique et graphiques.
- Archives et synthèses.
