using System.Text.RegularExpressions;
using MimeKit;
using RadarBackend.Configuration;
using RadarBackend.Libraries;

namespace RadarBackend.Services.impl
{
    public class EmailService(
        IFluidParserWrapper fluidParser,
        IRadarConfiguration radarConfiguration,
        ISmtpConfiguration smtpConfiguration,
        ISmtpService smtpService,
        ILogger<EmailService> logger
    ) : IEmailService
    {
        /// <summary>
        /// Send an email notification
        /// </summary>
        /// <param name="recipient">The recipients of the email</param>
        /// <param name="subject">The subject of the email</param>
        /// <param name="templateName">The name of the liquid template</param>
        /// <param name="model">The model containing the values for the liquid template</param>
        /// <returns>Error message if any</returns>
        public string SendEmail(string recipient, string subject, string templateName, object model)
        {
            try
            {
                var message = new MimeMessage();
                message.From.Add(
                    new MailboxAddress(string.Format("Radar-{0}", radarConfiguration.Environment), smtpConfiguration.EmailFrom)
                );

                foreach (string recipientEmail in EmailsAsArray(recipient))
                {
                    message.To.Add(new MailboxAddress("", recipientEmail));
                }
                message.Subject = subject;
                string emailBody = "";
                emailBody = fluidParser.Parse(string.Format("{0}/{1}.liquid", "EmailTemplates", templateName), model);
                var bodyBuilder = new BodyBuilder { HtmlBody = emailBody };
                message.Body = bodyBuilder.ToMessageBody();
                smtpService.SendEmail(smtpConfiguration.SmtpHost, smtpConfiguration.SmtpPort, message);
                logger.LogInformation($"Email sent from template '{templateName}' to '{recipient}'.");
                return string.Empty;
            }
            //Don't fail the action just log the error
            catch (Exception e)
            {
                var message = $"Failed to send email from template {templateName} to {recipient}: {e.Message}.";
                logger.LogError(e, message);
                return message;
            }
        }

        /// <summary>
        /// Normalise a recipient list for an email
        /// </summary>
        /// <param name="email">The string to normalise</param>
        /// <returns>Normalised recipient list</returns>
        public string FormatEmailRecipient(string email)
        {
            return Regex.Replace(email.ToLower().Trim(), "[\\s,]+", ",").Trim(',');
        }

        /// <summary>
        /// Parses a comma or space separated list of values into an array or strings
        /// </summary>
        /// <param name="emails">A comma or space separated list</param>
        /// <returns>The parsed array</returns>
        public string[] EmailsAsArray(string emails)
        {
            return FormatEmailRecipient(emails).Split(',');
        }

        /// <summary>
        /// Checks that email addresses are from a valid domain
        /// </summary>
        /// <param name="emails">A string which may contain 1 or more address separated by spaces or commas</param>
        /// <returns>Error message or empty string on success</returns>
        public string ValidateDomains(string emails)
        {
            var validEmailDomains = EmailsAsArray(smtpConfiguration.ValidEmailDomains);
            var invalidAddresses = EmailsAsArray(emails).Where(email => !validEmailDomains.Any(domain => email.EndsWith("@" + domain)));
            if (invalidAddresses.Count() > 0)
            {
                var invalidFormatted = string.Join(", ", invalidAddresses.Select(email => $"'{email}'"));
                var validFormatted = string.Join(", ", validEmailDomains.Select(domain => $"'@{domain}'"));
                return $"The following email addresses are not allowed: {invalidFormatted}. Valid email domains are: {validFormatted}.";
            }
            return string.Empty;
        }
    }
}
