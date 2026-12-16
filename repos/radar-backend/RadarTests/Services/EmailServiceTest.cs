using System.Collections;
using Microsoft.Extensions.Logging;
using MimeKit;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class EmailServiceTest
    {
        private class TestBundle
        {
            public required IFluidParserWrapper FluidParserWrapper { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required ISmtpConfiguration SmtpConfiguration { get; set; }
            public required ISmtpService SmtpService { get; set; }
            public required ILogger<EmailService> Logger { get; set; }
            public required EmailService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var fluidParserWrapper = Dependencies.GetInstance<IFluidParserWrapper>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var smtpConfiguration = Dependencies.GetInstance<ISmtpConfiguration>();
            var smtpService = Dependencies.GetInstance<ISmtpService>();
            var logger = Dependencies.GetInstance<ILogger<EmailService>>();
            return new TestBundle
            {
                FluidParserWrapper = fluidParserWrapper,
                RadarConfiguration = radarConfiguration,
                SmtpConfiguration = smtpConfiguration,
                SmtpService = smtpService,
                Logger = logger,
                Service = new EmailService(fluidParserWrapper, radarConfiguration, smtpConfiguration, smtpService, logger),
            };
        }

        [Test]
        public void ValidateDomainsSuccess()
        {
            var bundle = GetBundle();
            string response = bundle.Service.ValidateDomains("foo@trellix.com, bar@mcafee.com,,");
            Assert.IsEmpty(response);
        }

        [Test]
        public void ValidateDomainsError()
        {
            var bundle = GetBundle();
            string response = bundle.Service.ValidateDomains("foo@trellox.com, bar@mcaafe.com,,another@mcafee.com");
            Assert.AreEqual(
                "The following email addresses are not allowed: 'foo@trellox.com', 'bar@mcaafe.com'. "
                    + "Valid email domains are: '@mcafee.com', '@trellix.com'.",
                response
            );
        }

        [Test, TestCaseSource(typeof(EmailTestCases))]
        public void FormatEmailRecipient(string originalEmail, string formatEmail, string[] _)
        {
            var bundle = GetBundle();
            string actual = bundle.Service.FormatEmailRecipient(originalEmail);
            Assert.AreEqual(actual, formatEmail);
        }

        [Test, TestCaseSource(typeof(EmailTestCases))]
        public void EmailAsList(string originalEmail, string _, string[] asArray)
        {
            var bundle = GetBundle();
            string[] actual = bundle.Service.EmailsAsArray(originalEmail);
            JsonAssert.AreEqual(actual, asArray);
        }

        [Test]
        public void SendEmailSuccessTest()
        {
            var bundle = GetBundle();
            var message = new MimeMessage();
            message.From.Add(new MailboxAddress("Radar-dev", "noreply@trellix.com"));
            message.To.Add(new MailboxAddress("", "user@trellix.com"));
            message.Subject = "Test subject";
            var bodyBuilder = new BodyBuilder { HtmlBody = "<p>Test</p>" };
            message.Body = bodyBuilder.ToMessageBody();
            var actual = bundle.Service.SendEmail("user@trellix.com", "Test subject", "test", new { });
            Assert.AreEqual(string.Empty, actual);
            bundle.SmtpService.Received().SendEmail("smpt.example.com", 25, Arg.Any<MimeMessage>());
            bundle.FluidParserWrapper.Received().Parse("EmailTemplates/test.liquid", new { });
        }

        [Test]
        public void SendEmailFailureTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SendEmail("error@trellix.com", "Test subject", "test", new { });
            Assert.AreEqual("Failed to send email from template test to error@trellix.com: oops.", actual);
            bundle.FluidParserWrapper.Received().Parse("EmailTemplates/test.liquid", new { });
        }

        class EmailTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[] { "person1@example.com", "person1@example.com", new string[] { "person1@example.com" } };
                yield return new object[] { " person1@example.com ", "person1@example.com", new string[] { "person1@example.com" } };
                yield return new object[]
                {
                    "person1@example.com, person2@example.com",
                    "person1@example.com,person2@example.com",
                    new string[] { "person1@example.com", "person2@example.com" },
                };
                yield return new object[]
                {
                    "person1@example.com, person2@example.com ",
                    "person1@example.com,person2@example.com",
                    new string[] { "person1@example.com", "person2@example.com" },
                };
                yield return new object[]
                {
                    ", , , person1@example.com, , person2@example.com,,,",
                    "person1@example.com,person2@example.com",
                    new string[] { "person1@example.com", "person2@example.com" },
                };
            }
        }
    }
}
