namespace RadarBackend.Configuration.impl
{
    public class AuthenticationConfiguration : IAuthenticationConfiguration
    {
        public required string CookieDomain { get; set; }
        public required string EntityId { get; set; }
        public required bool IsSignupEnabled { get; set; }
        public required string OrbitServiceAccountName { get; set; }
        public required string OrbitServiceAccountPassword { get; set; }
        public required string SSOLoginUrl { get; set; }
        public required string SSORadarCallback { get; set; }
    }
}
