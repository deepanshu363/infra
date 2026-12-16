using Amazon.SecretsManager.Model;

namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsCredential
    {
        public JenkinsCredential()
        {
            Tags = new List<Tag>();
        }

        public string Name { get; set; }
        public string Description { get; set; }
        public string SecretString { get; set; }
        public List<Tag> Tags { get; set; }

        public void AddTag(string key, string value)
        {
            Tags.Add(new Tag { Key = key, Value = value });
        }
    }
}
