/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.storescreenshots

/**
 * Marketing copy of the store screenshots. Headlines are split in two so the second half can be
 * set in the accent colour. Every claim must stay true of the app: check it when a feature changes.
 */
data class Headline(val plain: String, val accent: String)

data class FeatureCopy(val eyebrow: String, val headline: Headline, val subtitle: String)

data class Fact(val value: String, val label: String)

data class ClosingCopy(val headline: Headline, val facts: List<Fact>, val footer: String)

data class BannerCopy(val headline: Headline, val tagline: String)

/** Names of the demo categories, in the language of the screenshots. */
data class CategoryNames(val favorites: String, val movies: String, val games: String, val nonTv: String)

data class StoreCopy(
    val home: FeatureCopy,
    val categories: FeatureCopy,
    val appPanel: FeatureCopy,
    val applications: FeatureCopy,
    val gradients: FeatureCopy,
    val onlinePhotos: FeatureCopy,
    val closing: ClosingCopy,
    val banner: BannerCopy,
    val categoryNames: CategoryNames,
)

val FrenchCopy = StoreCopy(
    home = FeatureCopy(
        eyebrow = "01 · Accueil",
        headline = Headline("Vos applis,\n", "sur grand écran."),
        subtitle = "Les bannières de vos applis, rangées par catégories et pilotées à la télécommande.",
    ),
    categories = FeatureCopy(
        eyebrow = "02 · Catégories",
        headline = Headline("Ligne ou grille,\n", "à vous de voir."),
        subtitle = "Nom, tri, hauteur de ligne ou nombre de colonnes : chaque catégorie à votre goût.",
    ),
    appPanel = FeatureCopy(
        eyebrow = "03 · Applis",
        headline = Headline("Un appui long,\n", "et tout est là."),
        subtitle = "Ouvrir, déplacer avec les flèches, masquer, infos de l’appli ou désinstaller.",
    ),
    applications = FeatureCopy(
        eyebrow = "04 · Applications",
        headline = Headline("Applis mobiles\n", "comprises."),
        subtitle = "Les applis sans version TV ont leur catégorie, les applis masquées restent à l’écart.",
    ),
    gradients = FeatureCopy(
        eyebrow = "05 · Fond d’écran",
        headline = Headline("Changez\n", "d’ambiance."),
        subtitle = "Dix dégradés, ou n’importe quelle image de l’appareil.",
    ),
    onlinePhotos = FeatureCopy(
        eyebrow = "06 · Photos en ligne",
        headline = Headline("Chaque jour,\n", "une autre vue."),
        subtitle = "Photos du jour de Bing et Wikimedia Commons, photos remarquables par thème ou recherche. Sans clé d’API.",
    ),
    closing = ClosingCopy(
        headline = Headline("Votre TV,\n", "votre launcher."),
        facts = listOf(
            Fact("0", "pub, traceur ou compte"),
            Fact("GPLv3", "libre et open source"),
            Fact("10", "dégradés inclus"),
            Fact("2", "permissions : Internet et désinstallation"),
        ),
        footer = "Gratuit · Open source · Android TV 8+",
    ),
    banner = BannerCopy(
        headline = Headline("Vos applis, ", "sur grand écran."),
        tagline = "Catégories · Grilles · Fonds d’écran",
    ),
    categoryNames = CategoryNames(
        favorites = "Favoris",
        movies = "Films et séries",
        games = "Jeux",
        nonTv = "Applications non TV",
    ),
)

val EnglishCopy = StoreCopy(
    home = FeatureCopy(
        eyebrow = "01 · Home",
        headline = Headline("Your apps,\n", "on the big screen."),
        subtitle = "The banners of your apps, sorted in categories and driven with the remote.",
    ),
    categories = FeatureCopy(
        eyebrow = "02 · Categories",
        headline = Headline("Rows or grids,\n", "your call."),
        subtitle = "Name, sort order, row height or number of columns: each category your way.",
    ),
    appPanel = FeatureCopy(
        eyebrow = "03 · Apps",
        headline = Headline("Hold OK,\n", "do more."),
        subtitle = "Open, move with the arrows, hide, see app info or uninstall.",
    ),
    applications = FeatureCopy(
        eyebrow = "04 · Applications",
        headline = Headline("Phone apps\n", "welcome too."),
        subtitle = "Apps without a TV version get their own category, hidden apps stay out of sight.",
    ),
    gradients = FeatureCopy(
        eyebrow = "05 · Wallpaper",
        headline = Headline("Set the\n", "mood."),
        subtitle = "Ten gradients, or any picture from the device.",
    ),
    onlinePhotos = FeatureCopy(
        eyebrow = "06 · Online photos",
        headline = Headline("A new view,\n", "every day."),
        subtitle = "Pictures of the day from Bing and Wikimedia Commons, featured pictures by topic, or a search. No API key.",
    ),
    closing = ClosingCopy(
        headline = Headline("Your TV,\n", "your launcher."),
        facts = listOf(
            Fact("0", "ads, trackers or account"),
            Fact("GPLv3", "free and open source"),
            Fact("10", "built-in gradients"),
            Fact("2", "permissions: internet and uninstall"),
        ),
        footer = "Free · Open source · Android TV 8+",
    ),
    banner = BannerCopy(
        headline = Headline("Your apps, ", "on the big screen."),
        tagline = "Categories · Grids · Wallpapers",
    ),
    categoryNames = CategoryNames(
        favorites = "Favorites",
        movies = "Movies & series",
        games = "Games",
        nonTv = "Non-TV Applications",
    ),
)
