namespace RadarBackend.Configuration
{
    public interface IAuthenticationConfiguration
    {
        string CookieDomain { get; }
        string EntityId { get; }
        bool IsSignupEnabled { get; }
        string OrbitServiceAccountName { get; }
        string OrbitServiceAccountPassword { get; }
        string SSOLoginUrl { get; }
        string SSORadarCallback { get; }
    }
}
