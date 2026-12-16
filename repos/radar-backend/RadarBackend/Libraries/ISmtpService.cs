using MimeKit;

namespace RadarBackend.Libraries
{
    public interface ISmtpService
    {
        void SendEmail(string smtpHost, int smtpPort, MimeMessage message);
    }
}
