using MailKit.Net.Smtp;
using MailKit.Security;
using MimeKit;

namespace RadarBackend.Libraries.impl
{
    public class SmtpService(ISmtpClient _client) : ISmtpService
    {
        /// <summary>
        /// Send an email
        /// </summary>
        /// <param name="smtpHost">The smtp host to use</param>
        /// <param name="smtpPort">The smtp port to use</param>
        /// <param name="message">The message to send</param>
        public void SendEmail(string smtpHost, int smtpPort, MimeMessage message)
        {
            _client.Connect(smtpHost, smtpPort, SecureSocketOptions.StartTls);
            _client.Send(message);
            _client.Disconnect(true);
        }
    }
}
