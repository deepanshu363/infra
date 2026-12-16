using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Credential;

namespace RadarBackend.Models.Output.Credential
{
    public class CredentialDto : Dto<string>
    {
        public required string Id { get; set; }
        public required string Type { get; set; }
        public required string Description { get; set; }
        public string? Access { get; set; }
        public bool Custom { get; set; }
        public bool Optional { get; set; }
        public bool Available { get; set; }
        public string? Username { get; set; }

        public override string Identity() => Id;

        /// <summary>
        /// Creates the dto for a pre-configured credential that is not available
        /// </summary>
        /// <param name="config">The credential config</param>
        /// <returns>The pre-configured credential dto</returns>
        public static CredentialDto Create(CredentialConfig config) =>
            new CredentialDto
            {
                Id = config.Id,
                Type = config.Type,
                Description = config.Description,
                Access = config.Access,
                Custom = false,
                Optional = config.Optional,
                Available = false,
                Username = null,
            };

        /// <summary>
        /// Creates the dto for a pre-configured credential that is available
        /// </summary>
        /// <param name="config">The credential config</param>
        /// <returns>The pre-configured credential dto</returns>
        public static CredentialDto Create(CredentialConfig config, JenkinsCredentialModel model) =>
            new CredentialDto
            {
                Id = config.Id,
                Type = config.Type,
                Description = model.Description,
                Access = config.Access,
                Custom = false,
                Optional = config.Optional,
                Available = true,
                Username = model.Username,
            };

        /// <summary>
        /// Creates the dto for a custom credential
        /// </summary>
        /// <param name="model">The credential model collected from AWS</param>
        /// <returns>The custom credential dto</returns>
        public static CredentialDto Create(JenkinsCredentialModel model) =>
            new CredentialDto
            {
                Id = model.Id,
                Type = model.Type,
                Description = model.Description,
                Access = null,
                Custom = true,
                Optional = true,
                Available = true,
                Username = model.Username,
            };
    }
}
