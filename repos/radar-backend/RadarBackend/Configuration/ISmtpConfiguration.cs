namespace RadarBackend.Configuration
{
    public interface ISmtpConfiguration
    {
        string EmailFrom { get; }
        string EmailServer { get; }
        string OrbitTeamEmail { get; }
        string RadarEmailFrom { get; }
        string SmtpHost { get; }
        int SmtpPort { get; }
        string ValidEmailDomains { get; }
    }
}
