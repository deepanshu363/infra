using System.DirectoryServices.Protocols;

namespace RadarBackend.Libraries.impl
{
    public class SearchResponseWrapper : ISearchResponseWrapper
    {
        public SearchResponse searchResponse { get; set; }

        public string GetPropertyValue(string property)
        {
            string value = null;
            if (searchResponse != null && searchResponse.Entries.Count > 0 && searchResponse.Entries[0].Attributes.Contains(property))
            {
                value = searchResponse.Entries[0].Attributes[property][0].ToString();
            }
            return value;
        }
    }
}
