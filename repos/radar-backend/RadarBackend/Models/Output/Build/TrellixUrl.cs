using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public static class TrellixUrl
    {
        /// <summary>
        /// Constructs a Radar Build URL.
        /// Example: https://radar-dev.orbit.corp.entsec.com/Products/ESP/11.0.0/ESP/11.0.0/trunk/666683
        /// </summary>
        /// <param name="radarClientUrl">The Radar Client url</param>
        /// <param name="product">The product</param>
        /// <param name="config">The component config</param>
        /// <param name="component">The component</param>
        /// <param name="buildRecord">The build record</param>
        /// <returns>A Radar Build URL</returns>
        public static string ForRadar(
            string radarClientUrl,
            Product product,
            ComponentConfig config,
            Component component,
            BuildRecord buildRecord
        )
        {
            string template = radarClientUrl + "Product/{0}/Builds/{1}/{2}/{3}/{4}";
            var values = new List<string>()
            {
                product.ProductShortName,
                config.ShortName,
                component.ComponentVersion,
                buildRecord.Branch,
                buildRecord.BuildNumber.ToString(),
            };
            if (buildRecord.PackageNumber.HasValue)
            {
                template += ".{5}";
                values.Add(buildRecord.PackageNumber.Value.ToString());
            }
            return string.Format(template, values.Select(v => Uri.EscapeDataString(v)).ToArray());
        }

        /// <summary>
        /// Create a link the a build in ECM
        /// </summary>
        /// <param name="ecmMasterId">The record ID of the build in ECM</param>
        /// <param name="ecmUrl">The url of the Ecm web service</param>
        /// <returns>A link the a build in ECM</returns>
        public static string ForEcm(string ecmMasterId, string ecmUrl)
        {
            return string.Format("{0}{1}{2}", ecmUrl, "BTViewDetails.aspx?ID=", ecmMasterId);
        }
    }
}
