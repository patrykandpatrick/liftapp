package com.patrykandpatrick.liftapp.domain.di

import javax.inject.Qualifier

object PreferenceQualifier {
    @Qualifier annotation class GoalInfoVisible

    @Qualifier annotation class LongDistanceUnit

    @Qualifier annotation class ActivePlan

    @Qualifier annotation class PlanSettings

    @Qualifier annotation class Is24H
}
