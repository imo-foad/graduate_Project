package com.alumniconnect.ai.core.navigation

/**
 * وجهات التطبيق كنوع مغلق.
 *
 * الفايدة: لما شاشة تنفّذ الانتقال، بتبني `AppDestination` بدل نص حر،
 * والـ compiler بيضمن إن المسار والوسائط صح. أي وجهة جديدة بتضاف هنا وفي
 * `AppNavHost` فقط.
 */
sealed interface AppDestination {
    val route: String

    data object SignIn : AppDestination {
        override val route: String get() = AppRoutes.SIGN_IN
    }

    data object Register : AppDestination {
        override val route: String get() = AppRoutes.REGISTER
    }

    data object EmailConfirmation : AppDestination {
        override val route: String get() = AppRoutes.EMAIL_CONFIRMATION
    }

    data object Feed : AppDestination {
        override val route: String get() = AppRoutes.FEED
    }

    data object Bookmarks : AppDestination {
        override val route: String get() = AppRoutes.BOOKMARKS
    }

    data object Opportunities : AppDestination {
        override val route: String get() = AppRoutes.OPPORTUNITIES
    }

    data object Profile : AppDestination {
        override val route: String get() = AppRoutes.PROFILE
    }

    data object Company : AppDestination {
        override val route: String get() = AppRoutes.COMPANY
    }

    data object Notifications : AppDestination {
        override val route: String get() = AppRoutes.NOTIFICATIONS
    }

    data object Admin : AppDestination {
        override val route: String get() = AppRoutes.ADMIN
    }

    /** تفاصيل فرصة بمعرّف فعلي. */
    data class OpportunityDetails(val opportunityId: String) : AppDestination {
        override val route: String get() = AppRoutes.opportunityDetails(opportunityId)
    }
}
