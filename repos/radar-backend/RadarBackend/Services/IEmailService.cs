namespace RadarBackend.Services
{
    public interface IEmailService
    {
        string SendEmail(string recipient, string subject, string templateName, object model);
        string FormatEmailRecipient(string email);
        string[] EmailsAsArray(string emails);
        string ValidateDomains(string emails);
    }
}
