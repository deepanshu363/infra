using System.Net;
using System.Net.Http.Headers;
using System.Text.Json;
using System.Web;
using RadarBackend.Configuration;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Repositories;

namespace RadarBackend.Libraries.impl
{
    public class ApiUtils(
        TimeProvider timeProvider,
        IIntegrationConfiguration integrationConfiguration,
        ISmtpConfiguration smtpConfiguration,
        IBuildConfigurationRepository buildConfigurationRepository,
        IBuildRepository buildRepository
    ) : IApiUtils
    {
        public string Get(string url, string token)
        {
            var request = (HttpWebRequest)WebRequest.Create(url);
            if (token != null)
            {
                request.Headers.Add("Authorization", "Bearer " + token);
            }
            request.Method = "GET";
            using (var response = (HttpWebResponse)request.GetResponse())
            using (var reader = new StreamReader(response.GetResponseStream()))
            {
                return reader.ReadToEnd();
            }
        }

        public T Get<T>(string url, string token)
        {
            var response = Get(url, token);
            return JsonSerializer.Deserialize<T>(response);
        }

        public string UpdateEcm(string url)
        {
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.Method = "GET";

            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())

            using (StreamReader reader = new StreamReader(response.GetResponseStream()))
            {
                string responseText = reader.ReadToEnd();

                return responseText;
            }
        }

        public string JenkinsGETApiHelper(string url, string encodedAuth)
        {
            string responseText = string.Empty;
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = "GET";
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())

            using (StreamReader reader = new StreamReader(response.GetResponseStream()))
            {
                responseText = reader.ReadToEnd();
            }

            return responseText;
        }

        public Tuple<int, string> JenkinsGETApiHelperWithStatus(string url, string encodedAuth)
        {
            string responseText = string.Empty;
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = "GET";
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (StreamReader reader = new StreamReader(response.GetResponseStream()))
            {
                responseText = reader.ReadToEnd();
                return Tuple.Create((int)response.StatusCode, responseText);
            }
        }

        public bool JenkinsCheckJobGETApiHelper(string url, string encodedAuth)
        {
            try
            {
                var request = (HttpWebRequest)WebRequest.Create(url);
                request.Headers.Add("Authorization", "Basic " + encodedAuth);
                request.Method = "GET";
                using (var response = (HttpWebResponse)request.GetResponse())
                {
                    return (int)response.StatusCode < 400;
                }
            }
            catch (Exception)
            {
                return false;
            }
        }

        public string JenkinsRequestApiHelper(string url, string encodedAuth, string Method)
        {
            string responseText = string.Empty;
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.AllowAutoRedirect = false;
            request.Method = Method;
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (StreamReader reader = new StreamReader(response.GetResponseStream()))
            {
                responseText = reader.ReadToEnd();
            }
            return responseText;
        }

        public void JenkinsRequestApiHelperWithPayload(string url, string encodedAuth, string payload, bool failSilently = false)
        {
            var request = (HttpWebRequest)WebRequest.Create(url);
            request.ContentType = "application/xml";
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.AllowAutoRedirect = false;
            request.Method = "POST";
            using (var writer = new StreamWriter(request.GetRequestStream()))
            {
                writer.Write(payload);
                writer.Flush();
                writer.Close();
            }
            try
            {
                request.GetResponse().Dispose();
            }
            catch (Exception e)
            {
                if (!failSilently)
                {
                    throw e;
                }
            }
        }

        public string JenkinsRequestApiHelperWithScript(string url, string encodedAuth, string script)
        {
            string responseText = string.Empty;
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url + "/scriptText");
            request.ContentType = "application/x-www-form-urlencoded";
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.AllowAutoRedirect = false;
            request.Method = "POST";

            using (var writer = new StreamWriter(request.GetRequestStream()))
            {
                script = "script=" + HttpUtility.UrlEncode(script);
                writer.Write(script);
                writer.Flush();
                writer.Close();
            }

            using (var response = (HttpWebResponse)request.GetResponse())
            using (var reader = new StreamReader(response.GetResponseStream()))
            {
                responseText = reader.ReadToEnd();
            }

            return responseText;
        }

        public IEnumerable<string> JenkinsRequestCookieAndCrumbApiHelper(string url, string encodedAuth, string Method)
        {
            string responseText = string.Empty;
            var cookieCrumb = new List<string>();
            string requestUrl = url + "/crumbIssuer/api/json";
            var request = (HttpWebRequest)WebRequest.Create(requestUrl);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = Method;

            using (var response = (HttpWebResponse)request.GetResponse())
            {
                cookieCrumb.Add(response.Headers.Get("Set-Cookie"));
                using (var reader = new StreamReader(response.GetResponseStream()))
                {
                    responseText = reader.ReadToEnd();
                }
            }
            cookieCrumb.Add(responseText);
            return cookieCrumb;
        }

        public string JenkinsRequestTokenApiHelper(
            string url,
            string username,
            string encodedAuth,
            string Method,
            string cookie,
            string crumb
        )
        {
            string responseText = string.Empty;
            string requestUrl =
                url + "/user/" + username + "/descriptorByName/jenkins.security.ApiTokenProperty/generateNewToken?newTokenName=matokan";
            var request = (HttpWebRequest)WebRequest.Create(requestUrl);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Headers.Add("Jenkins-Crumb", crumb);
            request.Headers.Add("Cookie", cookie);
            request.Method = Method;

            using (var response = (HttpWebResponse)request.GetResponse())
            using (var reader = new StreamReader(response.GetResponseStream()))
            {
                responseText = reader.ReadToEnd();
            }

            return responseText;
        }

        public JenkinsWorkflow GetJenkinsWorkflowByUrl(string url, string encodedAuth)
        {
            var request = (HttpWebRequest)WebRequest.Create(url);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = "GET";
            using (var response = (HttpWebResponse)request.GetResponse())
            using (var reader = new StreamReader(response.GetResponseStream()))
            {
                string responseText = reader.ReadToEnd();
                var result = JsonSerializer.Deserialize<JenkinsWorkflow>(responseText);
                return result;
            }
        }

        public GithubTag TagGithubRepository(
            string gitRepository,
            string encodedAuth,
            string tagName,
            string commit,
            GithubInstance githubInstance
        )
        {
            GithubTag result;
            //Remove .git
            gitRepository = FormatGitRepository(gitRepository);
            //Set url for tagging
            string tagURL = string.Format(githubInstance.Api, githubInstance.Domain) + "/repos/" + gitRepository + "/git/tags";
            //Create payload
            string json =
                "{"
                + "\"tag\":\""
                + tagName
                + "\","
                + "\"message\":\"Build tag "
                + tagName
                + "\","
                + "\"object\":\""
                + commit
                + "\","
                + "\"type\":\"commit\","
                + "\"tagger\":{"
                + "\"name\":\""
                + githubInstance.Username
                + "\","
                + "\"email\":\""
                + smtpConfiguration.OrbitTeamEmail
                + "\","
                + "\"date\":\""
                + timeProvider.GetUtcNow().UtcDateTime.ToString("yyyy-MM-ddTHH:mm:ss-00:00")
                + "\""
                + "}}";
            string location = tagURL;
            HttpStatusCode responseStatusCode;
            //Run request until it is not a redirect
            do
            {
                var request = (HttpWebRequest)WebRequest.Create(location);
                request.Headers.Add("Authorization", "Basic " + encodedAuth);
                request.ContentType = "application/json";
                request.Method = "POST";
                request.AllowAutoRedirect = false;
                if (!string.IsNullOrEmpty(githubInstance.Proxy))
                {
                    request.Proxy = new WebProxy(githubInstance.Proxy);
                    // https://docs.github.com/en/rest/overview/resources-in-the-rest-api?apiVersion=2022-11-28#user-agent-required
                    request.UserAgent = "trellix-shared";
                }
                //Add payload
                using (var writer = new StreamWriter(request.GetRequestStream()))
                {
                    writer.Write(json);
                    writer.Flush();
                    writer.Close();
                }
                using (var response = (HttpWebResponse)request.GetResponse())
                {
                    location = response.GetResponseHeader("Location");
                    responseStatusCode = response.StatusCode;
                    using (var reader = new StreamReader(response.GetResponseStream()))
                    {
                        string responseText = reader.ReadToEnd();
                        result = JsonSerializer.Deserialize<GithubTag>(responseText);
                    }
                }
            } while (responseStatusCode == HttpStatusCode.RedirectKeepVerb);

            //Set url for creating a reference
            tagURL = string.Format(githubInstance.Api, githubInstance.Domain) + "/repos/" + gitRepository + "/git/refs";
            //Create request
            //Create payload
            json = "{" + "\"ref\":\"refs/tags/" + tagName + "\"," + "\"sha\":\"" + commit + "\"" + "}";
            location = tagURL;
            do
            {
                var request = (HttpWebRequest)WebRequest.Create(location);
                request.Headers.Add("Authorization", "Basic " + encodedAuth);
                request.ContentType = "application/json";
                request.Method = "POST";
                request.AllowAutoRedirect = false;
                if (!string.IsNullOrEmpty(githubInstance.Proxy))
                {
                    request.Proxy = new WebProxy(githubInstance.Proxy);
                    // https://docs.github.com/en/rest/overview/resources-in-the-rest-api?apiVersion=2022-11-28#user-agent-required
                    request.UserAgent = "trellix-shared";
                }
                //Add payload
                using (var writer = new StreamWriter(request.GetRequestStream()))
                {
                    writer.Write(json);
                    writer.Flush();
                    writer.Close();
                }
                //Run request
                using (var response = (HttpWebResponse)request.GetResponse())
                {
                    location = response.GetResponseHeader("Location");
                    responseStatusCode = response.StatusCode;
                    using (var reader = new StreamReader(response.GetResponseStream()))
                    {
                        string responseText = reader.ReadToEnd();
                    }
                }
            } while (responseStatusCode == HttpStatusCode.RedirectKeepVerb);
            return result;
        }

        /// <summary>
        /// Gets GitHub API search results for repositories for owner
        /// </summary>
        /// <param name="encodedAuth"></param>
        /// <param name="ownerName"></param>
        /// <param name="githubRepository"></param>
        /// <param name="githubInstance"></param>
        /// <returns>The search results</returns>
        public SearchResults? GetRepositorySearchResults(
            string encodedAuth,
            string ownerName,
            string githubRepository,
            GithubInstance githubInstance
        )
        {
            //Set url for creating a reference
            string apiURL =
                string.Format(githubInstance.Api, githubInstance.Domain)
                + "/search/repositories?q="
                + githubRepository
                + "+user:"
                + ownerName
                + "+fork:true";

            //Create request
            var request = (HttpWebRequest)WebRequest.Create(apiURL);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = "GET";

            if (!string.IsNullOrEmpty(githubInstance.Proxy))
            {
                request.Proxy = new WebProxy(githubInstance.Proxy);
                // https://docs.github.com/en/rest/overview/resources-in-the-rest-api?apiVersion=2022-11-28#user-agent-required
                request.UserAgent = "trellix-shared";
            }
            try
            {
                //Run request
                using (var response = (HttpWebResponse)request.GetResponse())
                {
                    using (var reader = new StreamReader(response.GetResponseStream()))
                    {
                        string responseText = reader.ReadToEnd();
                        return JsonSerializer.Deserialize<SearchResults>(responseText);
                    }
                }
            }
            catch (WebException ex)
            {
                if (ex.Status == WebExceptionStatus.ProtocolError && ex.Response != null)
                {
                    var response = (HttpWebResponse)ex.Response;
                    // Check for code 422 - this is returned by GHE v3 API if user is not found
                    if ((int)response.StatusCode == 422)
                    {
                        return null;
                    }
                }

                throw;
            }
        }

        /// <summary>
        /// Gets a tag from Github
        /// </summary>
        /// <param name="gitRepository">The repository path</param>
        /// <param name="encodedAuth">The encoded authorization header</param>
        /// <param name="tagName">The name of the tag</param>
        /// <param name="githubInstance">The Github instance</param>
        /// <returns>The search results</returns>
        public RefTag? GetTag(string gitRepository, string encodedAuth, string tagName, GithubInstance githubInstance)
        {
            gitRepository = FormatGitRepository(gitRepository);

            //Set url for creating a reference
            string apiURL =
                string.Format(githubInstance.Api, githubInstance.Domain) + "/repos/" + gitRepository + "/git/ref/tags/" + tagName;

            //Create request
            var request = (HttpWebRequest)WebRequest.Create(apiURL);
            request.Headers.Add("Authorization", "Basic " + encodedAuth);
            request.Method = "GET";

            if (!string.IsNullOrEmpty(githubInstance.Proxy))
            {
                request.Proxy = new WebProxy(githubInstance.Proxy);
                // https://docs.github.com/en/rest/overview/resources-in-the-rest-api?apiVersion=2022-11-28#user-agent-required
                request.UserAgent = "trellix-shared";
            }
            try
            {
                //Run request
                using (var response = (HttpWebResponse)request.GetResponse())
                using (var reader = new StreamReader(response.GetResponseStream()))
                {
                    var responseText = reader.ReadToEnd();
                    return JsonSerializer.Deserialize<RefTag>(responseText);
                }
            }
            catch (WebException ex)
            {
                if (ex.Status == WebExceptionStatus.ProtocolError && ex.Response != null)
                {
                    var response = (HttpWebResponse)ex.Response;
                    // Check for not found
                    if (response.StatusCode == HttpStatusCode.NotFound)
                    {
                        return null;
                    }
                }

                throw;
            }
        }

        /// <summary>
        /// Queries an arbitrary URL with arbitrary Authorization header
        /// </summary>
        /// <param name="url">The URL to query</param>
        /// <param name="auth">The authorization header value</param>
        /// <returns>The status code as returned by the server response</returns>
        public int GenericGetRequestWithAuth(string url, string auth)
        {
            var request = (HttpWebRequest)WebRequest.Create(url);
            request.Headers.Add("Authorization", auth);
            request.Method = "GET";
            HttpStatusCode status;
            using (var response = (HttpWebResponse)request.GetResponse())
            {
                status = response.StatusCode;
            }
            return (int)status;
        }

        /// <summary>
        /// Forwards the request to read console log for a build
        /// </summary>
        /// <param name="url">The upstream URL to read</param>
        /// <param name="auth">Authentication for the request</param>
        /// <returns>The upstream response</returns>
        public HttpResponseMessage GetJenkinsConsoleLogResponse(string url, string auth)
        {
            var upstreamRequest = (HttpWebRequest)WebRequest.Create(url);
            upstreamRequest.Method = "GET";
            upstreamRequest.Accept = "application/json";
            upstreamRequest.Headers.Add("Authorization", "Basic " + auth);
            upstreamRequest.Headers.Add("Accept-Charset", "UTF-8");
            HttpWebResponse upstreamResponse;
            try
            {
                upstreamResponse = (HttpWebResponse)upstreamRequest.GetResponse();
            }
            catch (WebException e)
            {
                if (e.Response == null)
                {
                    throw;
                }
                upstreamResponse = (HttpWebResponse)e.Response;
            }

            // Codes that start with 2 are okay.
            // Codes that start with 4 are bad requests.
            // If we forward a 401 as is, it will log the user out of the UI and we don't want that.
            // Everything else: continues, redirects and any errors are all internal server errors
            // as far as we are concerned for the purposes of forwarding the request.
            HttpStatusCode code;
            switch ((int)upstreamResponse.StatusCode / 100)
            {
                case 2:
                    code = HttpStatusCode.OK;
                    break;
                case 4:
                    code = HttpStatusCode.BadRequest;
                    break;
                default:
                    code = HttpStatusCode.InternalServerError;
                    break;
            }

            var downstreamResponse = new HttpResponseMessage(code);
            downstreamResponse.Content = new StreamContent(
                upstreamResponse.GetResponseStream(),
                64 * 1024 // default buffer size is 4k, increase to 64k for better throughput
            );
            if (upstreamResponse.StatusCode == HttpStatusCode.OK)
            {
                downstreamResponse.Content.Headers.ContentType = new MediaTypeHeaderValue("text/plain");
                if (upstreamResponse.Headers["X-Text-Size"] != null)
                {
                    downstreamResponse.Headers.Add("X-Text-Size", upstreamResponse.Headers["X-Text-Size"]);
                }
                if (upstreamResponse.Headers["X-More-Data"] != null)
                {
                    downstreamResponse.Headers.Add("X-More-Data", upstreamResponse.Headers["X-More-Data"]);
                }
            }
            else
            {
                downstreamResponse.Content.Headers.ContentType = new MediaTypeHeaderValue("application/json");
            }
            return downstreamResponse;
        }

        /// <summary>
        /// Formats a git repository path
        /// </summary>
        /// <param name="gitRepository">The git repository path</param>
        /// <returns>Formatted git repository path</returns>
        private string FormatGitRepository(string gitRepository)
        {
            //Remove .git
            gitRepository = gitRepository.ToLower();

            if (gitRepository.Length > 4 && gitRepository.EndsWith(".git"))
            {
                gitRepository = gitRepository.Remove(gitRepository.Length - 4);
            }
            //Remove the first character if it is a forward slash
            if (gitRepository[0] == '/')
            {
                gitRepository = gitRepository.Remove(0, 1);
            }
            return gitRepository;
        }

        /// <summary>
        /// Gets a list of available VM templates
        /// </summary>
        /// <returns>List of VM templates</returns>
        public IEnumerable<VMTemplate> GetVmTemplates()
        {
            return Get<List<VMTemplate>>(
                integrationConfiguration.ProvisionerApiUrl + "/image/all",
                integrationConfiguration.ProvisionerApiToken
            );
        }

        /// <summary>
        /// Calls the CDA API for each build node leased in NPS that is associated with the buildRecord.
        /// </summary>
        /// <param name="buildRecordId"></param>
        public void NpsFreeLease(int buildRecordId)
        {
            var buildNodes = buildRepository.GetBuildNodesByBuildID(buildRecordId);
            if (!buildNodes.Any())
            {
                return;
            }
            var baseUrl = buildConfigurationRepository.GetValue("CDA_URL");
            var endpoint = "Services/Provisioning/CDAAPI/freeLease?jobGuid=";
            var username = integrationConfiguration.CdaUsername;
            var password = integrationConfiguration.CdaPassword;

            buildNodes
                .ToList()
                .ForEach(bn =>
                {
                    var url = $"{baseUrl.Value}/{endpoint}{bn.JobGuid}";

                    var request = (HttpWebRequest)WebRequest.Create(url);
                    request.Method = "GET";
                    request.Headers.Add("apiUsername", username);
                    request.Headers.Add("apiToken", password);

                    request.GetResponse();
                });
        }
    }
}
