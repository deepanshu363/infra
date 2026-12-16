using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Provision
{
    public class ProvisioningStatusModel
    {
        /// <summary>
        /// The ID of the server to Update
        /// </summary>
        public required int Id { get; set; }

        /// <summary>
        /// The status to set for this server
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Status { get; set; }

        /// <summary>
        /// The VM Name to set for this server
        /// </summary>
        public string? VmName { get; set; }

        /// <summary>
        /// The Ip for this server
        /// </summary>
        public string? Ip { get; set; }

        /// <summary>
        /// The operation for which this change occurred
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Operation { get; set; }
    }
}
