using System.Linq;
using System.Text;
using System.Text.Json;
using System.Web;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Job;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class JenkinsService(
        IAuthenticationConfiguration authenticationConfiguration,
        IIntegrationConfiguration integrationConfiguration,
        IApiUtils apiUtils,
        IFileUtils fileUtils,
        IJobConfigBuilder jobBuilder,
        IServerRepository serverRepository
    ) : IJenkinsService
    {
        /// <summary>
        /// Get the proxy url and append product short name to it.
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <returns>Proxy server url for product</returns>
        public string GetServerUrl(string productShortName)
        {
            return "https://" + integrationConfiguration.JenkinsReverseProxy + "/product/" + productShortName.Replace(" ", "_").ToLower();
        }

        /// <summary>
        /// Checks if a folder exists on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="path">The path of the folder to check</param>
        /// <returns>true if the folder exists</returns>
        public bool FolderExists(string productShortName, string path)
        {
            var url = GetServerUrl(productShortName);
            url += "/job/" + path.Replace(' ', '_').Replace("/", "/job/") + "/";
            string auth = GetProductAuthorization(productShortName);
            return apiUtils.JenkinsCheckJobGETApiHelper(url, auth);
        }

        /// <summary>
        /// Create the root folder on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        public void CreateRootFolder(string productShortName)
        {
            var url = GetServerUrl(productShortName) + "/createItem?name=" + productShortName.Replace(' ', '_');
            string payload = fileUtils.ReadFile("Launchpad/folder.xml");
            string auth = GetProductAuthorization(productShortName);
            apiUtils.JenkinsRequestApiHelperWithPayload(url, auth, payload, true);
        }

        /// <summary>
        /// Create a folder on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="path">The path to the parent folder</param>
        /// <param name="folder">The name of the new folder to create</param>
        public void CreateFolder(string productShortName, string path, string folder)
        {
            var url = GetServerUrl(productShortName);
            url += "/job/" + path.Replace(' ', '_').Replace("/", "/job/") + "/createItem?name=" + folder.Replace(' ', '_');
            string payload = fileUtils.ReadFile("Launchpad/folder.xml");
            string auth = GetProductAuthorization(productShortName);
            apiUtils.JenkinsRequestApiHelperWithPayload(url, auth, payload, true);
        }

        /// <summary>
        /// Renames a folder on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="oldPath">The old path to the folder</param>
        /// <param name="newPath">The new path to the folder</param>
        public void RenameFolder(string productShortName, string oldPath, string newPath)
        {
            if (oldPath != newPath)
            {
                var url = GetServerUrl(productShortName);
                oldPath = oldPath.Replace(' ', '_').Replace("/", "/job/");
                newPath = newPath.Replace(' ', '_');
                url += "/job/" + oldPath + "/confirmRename?newName=" + newPath;
                string auth = GetProductAuthorization(productShortName);
                apiUtils.JenkinsRequestApiHelper(url, auth, "POST");
            }
        }

        /// <summary>
        /// Deletes a folder on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="path">The path to the folder to delete</param>
        public void DeleteFolder(string productShortName, string path)
        {
            var url = GetServerUrl(productShortName);
            url += "/job/" + path.Replace(' ', '_').Replace("/", "/job/") + "/doDelete";
            string auth = GetProductAuthorization(productShortName);
            apiUtils.JenkinsRequestApiHelper(url, auth, "POST");
        }

        /// <summary>
        /// Creates a job on a Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="path">The metadata about the object to create</param>
        /// <param name="instance">The github instance to be used with the created item</param>
        public string CreatePath(string productShortName, JenkinsPath path, GithubInstance instance)
        {
            var serverUrl = GetServerUrl(productShortName);
            string url;
            path.ProductName = path.ProductName.Replace(' ', '_');
            path.ComponentName = path.ComponentName.Replace(' ', '_');
            // Update the job
            if (path.MovePrevious)
            {
                url = serverUrl + "/job/" + path.ProductName + "/job/" + path.ComponentName + "/job/" + path.JobName + "/config.xml";
            }
            // Create the job
            else
            {
                url = serverUrl + "/job/" + path.ProductName + "/job/" + path.ComponentName + "/createItem?name=" + path.JobName;
            }
            var payload = jobBuilder.Build(path, instance);
            string auth = GetProductAuthorization(productShortName);
            apiUtils.JenkinsRequestApiHelperWithPayload(url, auth, payload);
            return serverUrl + "/job/" + path.ProductName + "/job/" + path.ComponentName + "/job/" + path.JobName;
        }

        /// <summary>
        /// Deletes a job on a Jenkins server of a product
        /// </summary>
        /// <param name="job">The job to delete</param>
        public void DeleteJob(FlatJob job)
        {
            var url = GetServerUrl(job.Product.ProductShortName);
            url +=
                "/job/"
                + job.Product.ProductShortName.Replace(' ', '_')
                + "/job/"
                + job.Config.ShortName.Replace(' ', '_')
                + "/job/"
                + job.Job.Name
                + "/doDelete";
            string auth = GetProductAuthorization(job.Product.ProductShortName);
            apiUtils.JenkinsRequestApiHelper(url, auth, "POST");
        }

        /// <summary>
        /// Get the url and parameters of a Jenkins job
        /// </summary>
        /// <param name="productShortName">The product short name</param>
        /// <param name="componentShortName">The component short name</param>
        /// <param name="jobName">The build system job name</param>
        /// <param name="branch">An optional branch</param>
        /// <returns>The url and parameters of a Jenkins job</returns>
        public JenkinsJobUrlAndParams GetJobUrlAndParameters(
            string productShortName,
            string componentShortName,
            string jobName,
            string? branch
        )
        {
            var url = GetServerUrl(productShortName);
            url += "/job/" + productShortName.Replace(' ', '_');
            url += "/job/" + componentShortName.Replace(' ', '_');
            url += "/job/" + jobName;
            url += !string.IsNullOrEmpty(branch) ? "/job/" + HttpUtility.UrlEncode(branch) : "";
            url += "/api/json";
            string auth = GetProductAuthorization(productShortName);
            var workflow = apiUtils.GetJenkinsWorkflowByUrl(url, auth);
            var paramsProperty = workflow.property.Where(p => p._class == "hudson.model.ParametersDefinitionProperty").FirstOrDefault();
            return new JenkinsJobUrlAndParams
            {
                parameters = paramsProperty == null ? new List<JenkinsParameterDefinition>() : paramsProperty.parameterDefinitions.ToList(),
                url = workflow.url,
            };
        }

        /// <summary>
        /// Get the branches of a Jenkins job
        /// </summary>
        /// <param name="job">The build system job object</param>
        /// <returns>The branches of a Jenkins job</returns>
        public IEnumerable<string> GetBranches(FlatJob job)
        {
            var url = GetServerUrl(job.Product.ProductShortName);
            url += "/job/" + job.Product.ProductShortName.Replace(' ', '_');
            url += "/job/" + job.Config.ShortName.Replace(' ', '_');
            url += "/job/" + job.Job.Name;
            url += "/api/json";
            string auth = GetProductAuthorization(job.Product.ProductShortName);
            var workflow = apiUtils.GetJenkinsWorkflowByUrl(url, auth);
            return workflow.jobs.Select(j => HttpUtility.UrlDecode(j.name));
        }

        /// <summary>
        /// Execute a groovy script on the Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="code">The code to execute</param>
        /// <returns>The output of the script</returns>
        public string Execute(string productShortName, string code)
        {
            var url = GetServerUrl(productShortName);
            string auth = GetProductAuthorization(productShortName);
            return apiUtils.JenkinsRequestApiHelperWithScript(url, auth, code);
        }

        /// <summary>
        /// Update the user roles on the Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="users">The list of users</param>
        /// <param name="role">The role to update</param>
        /// <param name="add">Whether to add or remove the users to the role</param>
        public void UpdateUserRoles(string productShortName, IEnumerable<User> users, string role, bool add)
        {
            var method = add ? "assignRole" : "unassignRole";
            var url = GetServerUrl(productShortName);
            var auth = GetProductAuthorization(productShortName);
            foreach (var user in users)
            {
                string projectRolesUrl =
                    url
                    + "/role-strategy/strategy/"
                    + method
                    + "?type=projectRoles&roleName="
                    + role
                    + "&sid="
                    + (user.Email ?? user.Username).Trim();
                apiUtils.JenkinsRequestApiHelper(projectRolesUrl, auth, "POST");
                string globalRolesUrl =
                    url
                    + "/role-strategy/strategy/"
                    + method
                    + "?type=globalRoles&roleName="
                    + role
                    + "&sid="
                    + (user.Email ?? user.Username).Trim();
                apiUtils.JenkinsRequestApiHelper(globalRolesUrl, auth, "POST");
            }
        }

        /// <summary>
        /// Trigger a build for a Jenkins job
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="username">The name of the user that triggered the build</param>
        /// <param name="job">The job to trigger</param>
        /// <param name="parameters">The parameters to pass into the build</param>
        public void TriggerBuild(string productShortName, string username, IEnumerable<string> job, Dictionary<string, object> parameters)
        {
            var url = GetServerUrl(productShortName);
            string auth = GetProductAuthorization(productShortName);
            var payload = new
            {
                username,
                job,
                parameters = parameters.ToDictionary(kvp => kvp.Key, kvp => kvp.Value?.ToString() ?? string.Empty),
            };
            var script = fileUtils.ReadFile("Scripts/ScheduleBuild.groovy");
            script = script.Replace("%PAYLOAD%", JsonSerializer.Serialize(payload).Replace("\\", "\\\\"));
            var response = apiUtils.JenkinsRequestApiHelperWithScript(url, auth, script).Trim();
            if (response != "true")
            {
                var name = string.Join("/", job);
                throw new ApplicationException($"Failed to trigger a build for job '{name}'. Jenkins responded with '{response}'.");
            }
        }

        /// <summary>
        /// Forward the request for fetching the console logs to the Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="url">The url of the console log</param>
        /// <returns>The HTTP response returned by Jenkins</returns>
        public HttpResponseMessage GetConsoleLogResponse(string productShortName, string url)
        {
            string auth = GetProductAuthorization(productShortName);
            return apiUtils.GetJenkinsConsoleLogResponse(url, auth);
        }

        /// <summary>
        /// Call ApiUtils to make request to get token
        /// </summary>
        /// <param name="url">The server url</param>
        /// <param name="productShortName">The product name</param>
        /// <param name="encodedAuth">Encoded authorisation</param>
        /// <returns>Token</returns>
        public string GetJenkinsToken(string url, string productShortName, string encodedAuth)
        {
            var token = serverRepository.GetServerToken(productShortName);
            if (string.IsNullOrEmpty(token))
            {
                var rawCookieAndCrumb = apiUtils.JenkinsRequestCookieAndCrumbApiHelper(url, encodedAuth, "GET");
                var jenkinsCrumb = JsonSerializer.Deserialize<JenkinsCrumb>(rawCookieAndCrumb.ElementAt(1));
                var rawCookie = rawCookieAndCrumb.ElementAt(0);
                var cookie = rawCookie.Substring(0, rawCookie.IndexOf(";"));
                var username = authenticationConfiguration.OrbitServiceAccountName;
                var requestResponse = apiUtils.JenkinsRequestTokenApiHelper(url, username, encodedAuth, "POST", cookie, jenkinsCrumb.crumb);
                var jenkinsToken = JsonSerializer.Deserialize<JenkinsToken>(requestResponse);
                // token created
                token = jenkinsToken.data.tokenValue;
                // save token to db
                serverRepository.AddTokenToServer(productShortName, token);
            }
            return token;
        }

        /// <summary>
        /// Get the basic authorization header value for the Jenkins server of a product
        /// </summary>
        /// <param name="productShortName">The name of product whose server to return the authorization header value for</param>
        /// <returns>The basic authorization header value</returns>
        private string GetProductAuthorization(string productShortName)
        {
            var url = GetServerUrl(productShortName);
            var defaultAuth = GetDefaultAuthorization();
            string username = authenticationConfiguration.OrbitServiceAccountName;
            string token = GetJenkinsToken(url, productShortName, defaultAuth);
            return GetUserAccountAuthBase64(username, token);
        }

        /// <summary>
        /// Get the default basic authorization header value
        /// </summary>
        /// <returns>The basic authorization header value</returns>
        private string GetDefaultAuthorization()
        {
            string username = authenticationConfiguration.OrbitServiceAccountName;
            string password = authenticationConfiguration.OrbitServiceAccountPassword;
            return GetUserAccountAuthBase64(username, password);
        }

        /// <summary>
        /// Base64 encode a username and password credential
        /// </summary>
        /// <param name="username">The username to encode</param>
        /// <param name="password">The password to encode</param>
        /// <returns>The encoded username and password credential</returns>
        private static string GetUserAccountAuthBase64(string username, string password)
        {
            return Convert.ToBase64String(Encoding.GetEncoding("UTF-8").GetBytes(username + ":" + password));
        }
    }
}
