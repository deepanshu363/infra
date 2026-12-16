using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class ServerRepository(BaseContext context) : IServerRepository
    {
        /// <summary>
        /// Get server token
        /// </summary>
        /// <param name="productShortName">The product name</param>
        public string? GetServerToken(string productShortName)
        {
            var product = context.Products.AsNoTracking().Single(p => p.ProductShortName == productShortName && p.Active == 1);
            return product.Servers.SingleOrDefault(s => s.Active)?.Token;
        }

        /// <summary>
        /// Save token to server db
        /// </summary>
        /// <param name="productShortName">The product name</param>
        /// <param name="token">The token</param>
        public void AddTokenToServer(string productShortName, string token)
        {
            var server = context.Servers.SingleOrDefault(s =>
                s.Active && s.Product.ProductShortName == productShortName && s.Product.Active == 1
            );
            if (server != null)
            {
                server.Token = token;
            }
            context.SaveChanges();
        }

        /// <summary>
        /// Get a script by name
        /// </summary>
        /// <param name="name">The script name</param>
        /// <returns>A script</returns>
        public JenkinsScript? GetScriptByName(string name)
        {
            return context.JenkinsScripts.AsNoTracking().SingleOrDefault(s => s.Name.ToLower() == name.ToLower());
        }

        /// <summary>
        /// Get a list of all the scripts
        /// </summary>
        /// <returns>A list of scripts</returns>
        public IEnumerable<JenkinsScript> GetAllScripts()
        {
            return context.JenkinsScripts.AsNoTracking().OrderBy(s => s.Name).ToList();
        }

        /// <summary>
        /// create jenkins script record in database
        /// </summary>
        /// <param name="jenkinsScriptRecord">The jenkins script record</param>
        public void CreateNewJenkinsScriptRecord(JenkinsScriptRecord jenkinsScriptRecord)
        {
            context.JenkinsScriptRecords.Add(jenkinsScriptRecord);
            context.SaveChanges();
        }
    }
}
