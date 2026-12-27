package lt.setkus.pliuskis.data.di

import lt.setkus.pliuskis.core.analytics.AnalyticsDataReset
import lt.setkus.pliuskis.core.analytics.AnalyticsSink
import lt.setkus.pliuskis.core.analytics.AnalyticsTracker
import lt.setkus.pliuskis.core.analytics.ConsentGatedAnalyticsTracker
import lt.setkus.pliuskis.core.command.CommandExecutable
import lt.setkus.pliuskis.core.connect.Connectable
import lt.setkus.pliuskis.core.connect.Reconnectable
import lt.setkus.pliuskis.core.devicelist.DeviceSubscribable
import lt.setkus.pliuskis.core.plantsearch.PlantCatalogue
import lt.setkus.pliuskis.core.systemstate.SystemStateRequestable
import lt.setkus.pliuskis.core.systemstate.SystemStateSubscribable
import lt.setkus.pliuskis.data.ConnectMqttSource
import lt.setkus.pliuskis.data.command.water.MqttExecuteWaterCommand
import lt.setkus.pliuskis.data.devices.SubscribeDeviceTopics
import lt.setkus.pliuskis.data.plantsearch.BundledPlantCatalogue
import lt.setkus.pliuskis.data.systemstate.AwsSystemStateRequest
import lt.setkus.pliuskis.data.systemstate.SubscribeSystemStatusTopic
import org.koin.dsl.module

val dataModule =
    module {
        factory<SystemStateRequestable> { AwsSystemStateRequest(get()) }
        factory<Connectable> { ConnectMqttSource(get()) }
        factory<Reconnectable> { ConnectMqttSource(get()) }
        factory<DeviceSubscribable> { SubscribeDeviceTopics(get()) }
        factory<SystemStateSubscribable> { SubscribeSystemStatusTopic(get()) }
        factory<CommandExecutable<String>> { MqttExecuteWaterCommand(get()) }
        single<PlantCatalogue> { BundledPlantCatalogue() }
        single<AnalyticsTracker> { ConsentGatedAnalyticsTracker(get(), get<AnalyticsSink>()) }
        single<AnalyticsDataReset> { get<AnalyticsSink>() }
    }
