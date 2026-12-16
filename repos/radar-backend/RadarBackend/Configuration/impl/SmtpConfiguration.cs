namespace RadarBackend.Configuration.impl
{
    public class SmtpConfiguration : ISmtpConfiguration
    {
        public required string EmailFrom { get; set; }
        public required string EmailServer { get; set; }
        public required string OrbitTeamEmail { get; set; }
        public required string RadarEmailFrom { get; set; }
        public required string SmtpHost { get; set; }
        public required int SmtpPort { get; set; }
        public required string ValidEmailDomains { get; set; }
    }
}
