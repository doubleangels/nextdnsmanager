package com.doubleangels.nextdnsmanagement.core.model

/**
 * The switches of a profile, by their API names. Only switches that still
 * work are listed: on 2026-12-16 the API answered 204 to `googleSafeBrowsing`,
 * `idnHomographs`, `typosquatting` and `dga` but kept them off, so the app
 * hides them (API_VERIFICATION.md, finding 14). Unknown names from the API are ignored.
 */
public sealed interface Toggle {
    public val wire: String
}

public enum class SecurityGroup { Threats, Domains, Infrastructure, Content }

public enum class SecurityToggle(override val wire: String, public val group: SecurityGroup) : Toggle {
    ThreatIntelligenceFeeds("threatIntelligenceFeeds", SecurityGroup.Threats),
    AiThreatDetection("aiThreatDetection", SecurityGroup.Threats),
    Cryptojacking("cryptojacking", SecurityGroup.Threats),
    DnsRebinding("dnsRebinding", SecurityGroup.Threats),
    DnsDataExfiltration("dnsDataExfiltration", SecurityGroup.Threats),
    DnsPayloadDelivery("dnsPayloadDelivery", SecurityGroup.Threats),
    NewlyRegisteredDomains("nrd", SecurityGroup.Domains),
    NewlyActiveDomains("newlyActiveDomains", SecurityGroup.Domains),
    AlgorithmicallyGeneratedDomains("algorithmicallyGeneratedDomains", SecurityGroup.Domains),
    ParkedDomains("parking", SecurityGroup.Domains),
    HighRiskTlds("highRiskTlds", SecurityGroup.Domains),
    DynamicDns("ddns", SecurityGroup.Domains),
    FreeHostingDomains("freeHostingDomains", SecurityGroup.Domains),
    TunnelingEndpoints("tunnelingEndpoints", SecurityGroup.Infrastructure),
    DataDropServices("dataDropServices", SecurityGroup.Infrastructure),
    ResidentialHosting("residentialHosting", SecurityGroup.Infrastructure),
    UntrustedCertificates("untrustedCertificates", SecurityGroup.Infrastructure),
    FastFluxNetworks("fastFluxNetworks", SecurityGroup.Infrastructure),
    DecentralizedWebGateways("decentralizedWebGateways", SecurityGroup.Infrastructure),
    Csam("csam", SecurityGroup.Content),
}

public enum class PrivacyToggle(override val wire: String) : Toggle {
    DisguisedTrackers("disguisedTrackers"),
    AllowAffiliate("allowAffiliate"),
    RotatingAdDomains("rotatingAdDomains"),
}

public enum class ParentalToggle(override val wire: String) : Toggle {
    SafeSearch("safeSearch"),
    YoutubeRestrictedMode("youtubeRestrictedMode"),
    BlockBypass("blockBypass"),
}
