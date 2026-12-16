using System.Text;
using System.Text.RegularExpressions;
using Microsoft.Extensions.Primitives;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Libraries.impl
{
    public class BackendHelper(
        IAuthenticationConfiguration authenticationConfiguration,
        IApiUtils apiUtils,
        IHttpContextAccessor accessor,
        IRadarConfiguration radarConfiguration,
        ITaxonomyConfiguration taxonomyConfiguration,
        TimeProvider timeProvider
    ) : IBackendHelper
    {
        /// <summary>
        /// Returns the build information as a string
        /// Used for logging
        /// </summary>
        /// <param name="Build">The object containing the data to return as a string</param>
        /// <returns>The build information as a string</returns>
        public string GenerateBuildInfoAsString(BuildRecordModel Build)
        {
            return "\n\nBuild Details:"
                + "\nProduct: "
                + Build.Product
                + "\nComponent: "
                + Build.Component
                + "\nComponent Version: "
                + Build.ComponentVersion
                + "\nBuild Number: "
                + Build.BuildNumber
                + "\nURL: "
                + Build.URL;
        }

        /// <summary>
        /// Check for a valid test result
        /// </summary>
        /// <param name="result">The test result passed</param>
        /// <returns>True if this is a valid test result, false otherwise</returns>
        public bool CheckForValidTestResult(string result)
        {
            // FIXME: Externalize to database

            result = result.ToLower();

            if (result == "passed")
                return true;
            if (result == "failed")
                return true;
            if (result == "pending")
                return true;

            return false;
        }

        /// <summary>
        /// Check for a valid test architecture value
        /// </summary>
        /// <param name="value">The value passed</param>
        /// <returns>True if this is a valid test architecture, false otherwise</returns>
        public bool CheckForValidArchitectureValue(string value)
        {
            // FIXME: Externalize to database

            value = value.ToLower();

            if (value == "x86")
                return true;
            if (value == "x64")
                return true;

            return false;
        }

        /// <summary>
        /// Generate a time stamp given a date/time
        /// </summary>
        /// <param name="value">The data/time from which to generate the timestamp</param>
        /// <returns>A string representing a timestamp to milliseconds precision, e.g. 2009-05-21 10:35:13</returns>
        public string GetTimestamp(DateTime value)
        {
            return value.ToString("yyyy-MM-dd HH:mm");
        }

        /// <summary>
        /// Validates a string against a regEx for Taxonomy names
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string validateAgainstTaxonomyNameRegEx(string value)
        {
            string regExStr = taxonomyConfiguration.NamesRegEx;

            if (!validateAgainstRegEx(value, regExStr))
            {
                return "Only the following characters are allowed: alphanumeric, space, -, _";
            }

            return "";
        }

        /// <summary>
        /// Validates a string against a regEx for Taxonomy Owner names
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string validateAgainstTaxonomyOwnerNameRegEx(string value)
        {
            string regExStr = taxonomyConfiguration.OwnersNamesRegEx;

            if (!validateAgainstRegEx(value, regExStr))
            {
                return "Only the following characters are allowed: alphanumeric, space and -";
            }

            return "";
        }

        /// <summary>
        /// Validates a string against a regEx for Taxonomy versions
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string validateAgainstTaxonomyJobNameRegEx(string value)
        {
            string regExStr = taxonomyConfiguration.JobNameRegEx;

            if (!validateAgainstRegEx(value, regExStr))
            {
                return "Only the following characters are allowed: alphanumeric, -, _, .";
            }

            return "";
        }

        /// <summary>
        /// Validates a string against a regEx for Taxonomy versions
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string validateAgainstTaxonomyVersionRegEx(string value)
        {
            string regExStr = taxonomyConfiguration.VersionsRegEx;

            if (!validateAgainstRegEx(value, regExStr))
            {
                return "Only the following characters are allowed: alphanumeric, space, -, _, .";
            }

            return "";
        }

        /// <summary>
        /// Validates a string against a regEx for SCM
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <returns>An error message or empty string if success</returns>
        public string validateAgainstSCMValuesRegEx(string value)
        {
            string regExStr = radarConfiguration.SCMValuesRegEx;
            if (!validateAgainstRegEx(value, regExStr))
            {
                return "Only the following characters are allowed: alphanumeric, space, -, _, @, :, /, .";
            }

            return "";
        }

        /// <summary>
        /// Retrieves search results for given GitHub repository name for a user or organisation
        /// </summary>
        /// <param name="owner"></param>
        /// <param name="githubRepository"></param>
        /// <param name="githubInstance"></param>
        /// <returns></returns>
        public string SearchForRepoForOwner(string owner, string githubRepository, GithubInstance githubInstance)
        {
            try
            {
                // Authenticate for GitHub request
                string username = githubInstance.Username;
                string password = githubInstance.Token;
                string encoded = Convert.ToBase64String(Encoding.GetEncoding("UTF-8").GetBytes(username + ":" + password));

                // Retrieves all matching repos for specific GitHub owner
                var githubRepos = apiUtils.GetRepositorySearchResults(encoded, owner, githubRepository, githubInstance);

                if (githubRepos == null)
                {
                    return $"'{owner}' is not a valid GitHub user or organisation.";
                }

                // Find the matching repository
                var matchingRepository = githubRepos.items.FirstOrDefault(r => r.name.ToLower() == githubRepository.ToLower());

                // Check if provided repository exists under a specific owner
                if (matchingRepository != null)
                {
                    // Due to GitHub Branch Source plugin lack of support for forks, an error should be returned
                    if (matchingRepository.fork)
                    {
                        return "Due to current limitations of GitHub Jenkins plugins, forked repositories are not supported.";
                    }

                    // A repository meeting all the required criteria was found
                    return string.Empty;
                }
                else
                {
                    return $"'{owner}' does not own a repository named '{githubRepository}'.";
                }
            }
            catch (Exception ex)
            {
                return ex.Message;
            }
        }

        public string getActionString()
        {
            return radarConfiguration.MileStoneChangeAction;
        }

        public string getEncodedAuthorisation()
        {
            string username = authenticationConfiguration.OrbitServiceAccountName;
            string password = authenticationConfiguration.OrbitServiceAccountPassword;
            return Convert.ToBase64String(Encoding.GetEncoding("UTF-8").GetBytes(username + ":" + password));
        }

        /// <summary>
        /// Validates a string against a regEx
        /// </summary>
        /// <param name="value">The string to validate</param>
        /// <param name="regEx">The regular expression</param>
        /// <returns>True if the string matches the expression else false</returns>
        public bool validateAgainstRegEx(string value, string regEx)
        {
            Regex r = new Regex(regEx);
            return r.IsMatch(value);
        }

        public bool IsNotNullOrEqual(string? oldValue, string? newValue)
        {
            if (string.IsNullOrEmpty(newValue) || !string.IsNullOrEmpty(oldValue) && oldValue.Equals(newValue))
            {
                return false;
            }

            return true;
        }

        /// <summary>
        /// Get Random Generated String
        /// </summary>
        /// <returns>Random character string</returns>
        public string GetRandomString()
        {
            Random random = new Random();
            string characters = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
            StringBuilder result = new StringBuilder(20);
            for (int i = 0; i < 20; i++)
            {
                result.Append(characters[random.Next(characters.Length)]);
            }
            return result.ToString();
        }

        /// <summary>
        /// Returns the value of a form parameter.
        /// </summary>
        /// <param name="key">The key to look up</param>
        /// <returns>The value of a form parameter.</returns>
        public string GetParameter(string key)
        {
            var request = accessor.HttpContext?.Request;
            if (request == null)
            {
                throw new InvalidOperationException("The http request object is not available.");
            }
            var value = request.Form[key];
            if (value.Count == 0)
            {
                throw new BadRequestException($"The query parameter '{key}' is missing.");
            }
            return value.ToString();
        }

        /// <summary>
        /// Get Guid
        /// </summary>
        /// <returns>A Guid string</returns>
        public string getGuid()
        {
            Guid guid = Guid.NewGuid();
            return guid.ToString();
        }

        /// <summary>
        /// Convert the build artifact fileshare model to a db object
        /// and normalise the paths to the artifact
        /// </summary>
        /// <param name="model">The model from the user request</param>
        /// <param name="userId">The id of the current user</param>
        /// <returns>The db model for build artifact fileshare</returns>
        public BuildArtifactFileshare GetNormalisedArtifactFileshare(BuildArtifactFileshareModel model, int userId)
        {
            return new BuildArtifactFileshare()
            {
                Server = Regex.Replace(model.Server, "[\\\\/]+", "\\").Trim('\\'),
                RelativePath = Regex.Replace(model.RelativePath, "[\\\\/]+", "\\").Trim('\\'),
                CreatedBy = userId,
                CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
            };
        }

        public void SetCookie(string key, string value, DateTime expiry)
        {
            var options = new CookieOptions
            {
                Domain = authenticationConfiguration.CookieDomain,
                HttpOnly = false,
                Secure = false,
                SameSite = SameSiteMode.Lax,
                Expires = expiry,
            };
            var response = accessor.HttpContext?.Response;
            if (response == null)
            {
                throw new InvalidOperationException("The http response object is not available.");
            }
            response.Cookies.Append(key, value, options);
        }

        public async Task<TriggerBuildModel> GetParameters()
        {
            var request = accessor.HttpContext?.Request;
            if (request == null)
            {
                throw new InvalidOperationException("The http request object is not available.");
            }
            var model = new TriggerBuildModel { Id = 0, Parameters = new Dictionary<string, object>() };
            foreach (var kvp in request.Query)
            {
                model.Parameters[kvp.Key] = kvp.Value.ToString();
            }
            // Read body content
            request.EnableBuffering(); // Allows rereading the body
            request.Body.Position = 0;
            using var reader = new StreamReader(request.Body, Encoding.UTF8, leaveOpen: true);
            var body = await reader.ReadToEndAsync();
            request.Body.Position = 0;
            model.Parameters["payload"] = body;
            return model;
        }
    }
}
