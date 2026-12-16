using System.Text.Json;
using System.Text.RegularExpressions;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ServerService(
        IProductService productService,
        IJenkinsService jenkinsService,
        IServerRepository serverRepository,
        TimeProvider timeProvider
    ) : IServerService
    {
        /// <summary>
        /// Get a script by name
        /// </summary>
        /// <param name="name">The script name</param>
        /// <returns>A script</returns>
        public JenkinsScript? GetScriptByName(string name)
        {
            return serverRepository.GetScriptByName(name);
        }

        /// <summary>
        /// Get a list of all the scripts
        /// </summary>
        /// <returns>A list of scripts</returns>
        public IEnumerable<JenkinsScript> GetAllScripts()
        {
            return serverRepository.GetAllScripts();
        }

        /// <summary>
        /// create a jenkins script record
        /// </summary>
        /// <param name="serverId">The server id</param>
        /// <param name="scriptId">The script id</param>
        public void CreateNewJenkinsScriptRecord(int serverId, int scriptId)
        {
            serverRepository.CreateNewJenkinsScriptRecord(
                new JenkinsScriptRecord
                {
                    ServerId = serverId,
                    ScriptId = scriptId,
                    Time = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Get the list of parameters required by a script.
        /// </summary>
        /// <param name="script">The script body</param>
        /// <returns>The list of parameters</returns>
        public IEnumerable<string> GetScriptParameters(string script)
        {
            var parameters = new List<string>();
            //placeholder parameters are stored in the format - <%parameter>
            var pattern = @"(?<=\<%)(.*?)(?=\>)";
            //extract each parameter
            foreach (Match m in Regex.Matches(script, pattern))
            {
                if (!parameters.Contains(m.Groups[1].Value))
                {
                    parameters.Add(m.Groups[1].Value);
                }
            }
            return parameters;
        }

        /// <summary>
        /// replace the placeholders with the values entered by the user
        /// </summary>
        /// <param name="script">The script</param>
        /// <param name="parameterList">The list of parameters</param>
        /// <param name="parameterDict">The parameters entered by the user</param>
        /// <returns>A script with the placeholders replaced with user parameters</returns>
        public string ReplacePlaceholders(string script, IEnumerable<string> parameterList, IDictionary<string, string> parameterDict)
        {
            foreach (string p in parameterList)
            {
                script = script.Replace("<%" + p + ">", parameterDict[p]);
            }

            return script;
        }

        /// <summary>
        /// Wrap the scripts in a try/catch block.
        /// </summary>
        /// <param name="script">The script</param>
        /// <returns>A script wrapped in a try/catch</returns>
        public string TryCatchScriptWrapper(string script)
        {
            //get all imports in the script
            var allImports = script.Split('\n').Where(l => l.StartsWith("import")).ToList();
            var imports = string.Join("\n", allImports);
            //get the rest of the code
            var allCode = script.Split('\n').Where(l => !l.StartsWith("import")).ToList();
            var code = string.Join("\n", allCode);
            string template =
                "import groovy.json.*;"
                + imports
                + "try { "
                + code
                + "}"
                + "catch (Exception e) {  "
                + "   print JsonOutput.toJson([error: e.toString()]);"
                + "}";
            return template;
        }

        /// <summary>
        /// Executes the specified script on a Jenkins server
        /// </summary>
        /// <param name="scriptName">The name of the script to execute</param>
        /// <param name="parameters">The parameters to pass to the script</param>
        /// <param name="productId">The id of the product on whose server to execute the script</param>
        /// <returns>The Jenkins response</returns>
        public JenkinsResponse RunScript(string scriptName, Dictionary<string, string> parameters, int productId)
        {
            //Check if product exists
            var product = productService.GetProductById(productId);
            if (product == null)
            {
                throw new NotFoundException("product", productId);
            }
            //get script from the database
            var jenkinsScript = GetScriptByName(scriptName);
            if (jenkinsScript == null)
            {
                throw new NotFoundException("script", scriptName);
            }
            string script = TryCatchScriptWrapper(jenkinsScript.Script);
            //get list of parameters if any
            var parameterList = GetScriptParameters(jenkinsScript.Script);
            //check that the correct parameters are entered
            foreach (string p in parameterList)
            {
                if (!parameters.ContainsKey(p))
                {
                    throw new BadRequestException("Invalid script parameters.");
                }
            }
            //check if list is empty
            if (parameterList.Count() != 0)
            {
                //swap out placeholders with parameters
                script = ReplacePlaceholders(script, parameterList, parameters);
            }
            var status = productService.GetServerStatus(productId);
            // check if product has a server associated with it
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            var server = productService.GetServerByProduct(productId);
            //run script in the Jenkins script console
            string response = jenkinsService.Execute(product.ProductShortName, script);
            //create record in database
            CreateNewJenkinsScriptRecord(server.ServerId, jenkinsScript.Id);
            try
            {
                var jenkinsResponse = JsonSerializer.Deserialize<JenkinsResponse>(response)!;
                jenkinsResponse.productId = productId;
                return jenkinsResponse;
            }
            catch (Exception e)
            {
                var jenkinsResponse = new JenkinsResponse { error = e.Message, productId = productId };
                return jenkinsResponse;
            }
        }
    }
}
