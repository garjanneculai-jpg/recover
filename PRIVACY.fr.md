# Politique de confidentialité — Gnitia Recover

*Dernière mise à jour : 16 décembre 2026 · Version 4*

> Ceci est une traduction. La politique originale est rédigée en roumain (`PRIVACY.md`) ; en cas de différence entre les deux versions, la version roumaine prévaut.

## En bref
- **Gnitia ne reçoit, ne voit et ne conserve aucune donnée.** Tout reste sur votre téléphone.
- L'application **n'a pas l'autorisation d'accéder à Internet** : techniquement, elle ne peut rien envoyer nulle part.
- Pas de publicité, pas de statistiques, pas de comptes, pas de services tiers.

## 1. Responsable des données
Gnitia Recover est une application gratuite et open source qui fonctionne **entièrement en local**.
Le développeur (Gnitia, www.gnitia.com) ne collecte ni ne traite de données personnelles au moyen de l'application.
Les données enregistrées se trouvent uniquement sur votre appareil et sont sous votre contrôle exclusif.

## 2. Ce qui est enregistré sur votre téléphone
Seulement si vous activez les fonctions concernées, et seulement pour les applications que vous cochez :

| Données | Source | Finalité |
|---|---|---|
| Nom de l'expéditeur, nom de la conversation, texte et heure du message | les notifications reçues sur votre téléphone | pour voir les messages même si l'expéditeur les supprime ou les modifie |
| Images jointes aux notifications | les notifications reçues | idem |
| Copies des photos, vidéos, messages vocaux, documents et statuts | les dossiers multimédias de WhatsApp, WhatsApp Business, Telegram, Viber sur votre téléphone | pour les garder même si l'original est supprimé |
| Copies des fichiers des **dossiers supplémentaires** que vous choisissez | ces dossiers sur votre téléphone | pour les garder même si l'original est supprimé |
| **Historique de toutes les notifications** (titre, texte, heure, application) — *désactivé par défaut* | toutes les notifications reçues sur le téléphone, de n'importe quelle application | pour relire une notification fermée par erreur |
| **SMS et MMS** (numéro, texte, date, reçu/envoyé ; pour les MMS, aussi les photos / vidéos / sons joints) — *désactivé par défaut* | la base de messages de votre téléphone | pour en avoir une sauvegarde et pouvoir les remettre dans le téléphone |
| SMS reçus **uniquement pendant que** Gnitia Recover est l'application de messagerie par défaut (pendant une restauration) | le réseau mobile, via Android | pour qu'ils ne soient pas perdus : ils sont écrits dans la base de messages du téléphone et dans la sauvegarde |
| **Historique des appels** (numéro, nom enregistré par le téléphone, date, durée, type) — *désactivé par défaut* | le journal d'appels du téléphone | idem ; les noms s'affichent aussi à côté des SMS, sans accès aux contacts |
| Messages que vous envoyez avec **Répondre** dans l'application | vous | pour qu'ils apparaissent dans la conversation |
| Mots-clés, conversations épinglées / verrouillées / exclues, applications dont les notifications sont masquées | vous | fonctionnement de ces options |
| Vos paramètres (applications cochées, code PIN, langue, thème, etc.) | vous | fonctionnement de l'application |
| Une clé dérivée du mot de passe des sauvegardes (PBKDF2), **pas le mot de passe lui-même** | vous | pour pouvoir chiffrer les sauvegardes automatiques |

L'application **ne lit pas** les conversations à l'intérieur des autres applications, n'accède pas à vos comptes et ne se connecte
pas aux serveurs de WhatsApp, Meta, Telegram, etc.

## 3. Autorisations utilisées
- **Accès aux notifications** — pour enregistrer les messages des notifications des applications cochées.
- **Accès à tous les fichiers** (facultatif) — pour copier les fichiers multimédias reçus.
- **Notifications** — pour vous prévenir quand un message est supprimé ou modifié, et pour les alertes par mot-clé et l'état du service.
- **Empreinte / visage** (facultatif) — pour verrouiller l'application. Les données biométriques restent dans le système Android ; l'application ne les voit jamais.
- **Ignorer l'optimisation de la batterie** (facultatif) — pour qu'Android n'arrête pas l'application.
- **Service de premier plan** (facultatif, désactivé par défaut) — une notification permanente qui maintient l'application active.
- **Lecture des SMS et du journal d'appels** (facultative, demandée seulement quand vous activez leur sauvegarde) et **écriture du
  journal d'appels** (seulement quand vous choisissez de restaurer les appels).
- **Rôle d'application de messagerie par défaut** et **réception des SMS / MMS** (seulement si vous lancez une restauration des SMS
  et acceptez) — le seul moyen par lequel Android permet de réécrire des messages dans le téléphone. L'application **n'a pas
  l'autorisation d'envoyer des SMS**. Vous pouvez reprendre ce rôle à tout moment en choisissant une autre application de messagerie
  dans les Paramètres du téléphone.
- **Démarrage après redémarrage** — uniquement pour reprogrammer les vérifications locales et le widget.
- **Réponse aux notifications** — utilise le bouton « Répondre » que l'application de messagerie place dans sa propre notification ; aucun accès à votre compte.

L'application ne demande pas l'accès à Internet, aux contacts, à la localisation, au micro ni à l'appareil photo.

## 4. Où et combien de temps les données sont conservées
- Dans le stockage privé de l'application, sur le téléphone. Elles ne sont pas incluses dans les sauvegardes automatiques de Google.
- Aussi longtemps que vous le décidez : « Toujours », 30 jours, 90 jours ou 1 an (Paramètres → Conserver l'historique).
- Une **sauvegarde** n'est créée que lorsque vous la demandez ou, si vous activez la sauvegarde automatique, périodiquement dans le
  dossier que vous choisissez (par exemple un dossier synchronisé avec Google Drive). Les 3 dernières sauvegardes automatiques sont
  conservées. À partir de là, leur protection relève de votre responsabilité.
- Vous pouvez protéger les sauvegardes par un **mot de passe** (chiffrement AES-256 avec contrôle d'intégrité). Sans mot de passe,
  le fichier n'est pas chiffré — conservez-le en lieu sûr.
- **L'export des SMS et des appels** vers une page web n'a lieu que lorsque vous le demandez, à l'endroit que vous choisissez ; ce fichier n'est pas chiffré.
- Le widget de l'écran d'accueil affiche les derniers messages supprimés (jamais le texte des conversations verrouillées ; aucun
  texte si un code PIN ou une empreinte est défini, ou si vous le choisissez).

## 5. Suppression des données
- Paramètres → « Supprimer tout l'historique », ou suppression d'une conversation / d'un message / d'un fichier / de l'historique des notifications.
- La désinstallation de l'application supprime définitivement tout ce qu'elle a enregistré (les sauvegardes exportées ailleurs ne sont pas concernées).

## 6. Données d'autres personnes
Les messages enregistrés proviennent d'autres personnes. L'application est destinée **exclusivement à un usage personnel**, sur
votre propre téléphone, pour des messages que vous avez déjà reçus. Un tel usage purement personnel n'entre pas dans le champ du
RGPD (art. 2, paragraphe 2, point c), du règlement (UE) 2016/679). Si vous utilisez les messages d'autrui à d'autres fins (vous les
publiez, les partagez, les utilisez contre quelqu'un), vous devenez responsable du respect de la loi.

## 7. Âge minimum
L'application est destinée aux personnes âgées d'au moins 16 ans.

## 8. Vos droits
Gnitia ne détient aucune donnée vous concernant : il n'y a donc rien à vous fournir, corriger ou supprimer — vous contrôlez tout
directement dans l'application. Vous avez le droit d'introduire une réclamation auprès d'une autorité de protection des données —
en Roumanie l'ANSPDCP (www.dataprotection.ro), en France la CNIL, ou l'autorité de votre pays de résidence.

## 9. Modifications
Si cette politique change, la nouvelle version sera publiée ici et l'application vous demandera de l'accepter à nouveau.

## 10. Contact
www.gnitia.com
