using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Index("ProductId", "Active", Name = "IX_Servers_Active_Products", IsUnique = true)]
public partial class Server
{
    [Key]
    public int Id { get; set; }

    [StringLength(45)]
    public string? Ip { get; set; }

    [StringLength(100)]
    public string VmName { get; set; } = null!;

    [StringLength(6)]
    public string VmSize { get; set; } = null!;

    [StringLength(100)]
    public string? ServerImageType { get; set; }

    [StringLength(50)]
    public string? ServerImageVersion { get; set; }

    public int Status { get; set; }

    public int? CreatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime CreatedOn { get; set; }

    public int? UpdatedBy { get; set; }

    [Column(TypeName = "datetime")]
    public DateTime UpdatedOn { get; set; }

    public bool Active { get; set; }

    [StringLength(40)]
    [Unicode(false)]
    public string? Token { get; set; }

    public int ProductId { get; set; }

    [ForeignKey("CreatedBy")]
    [InverseProperty("ServerCreatedByNavigations")]
    public virtual User? CreatedByNavigation { get; set; }

    [InverseProperty("Server")]
    public virtual ICollection<JenkinsScriptRecord> JenkinsScriptRecords { get; set; } = new List<JenkinsScriptRecord>();

    [ForeignKey("ProductId")]
    [InverseProperty("Servers")]
    public virtual Product Product { get; set; } = null!;

    [InverseProperty("IdNavigation")]
    public virtual ICollection<ServerLogging> ServerLoggings { get; set; } = new List<ServerLogging>();

    [ForeignKey("Status")]
    [InverseProperty("Servers")]
    public virtual ServerStatus StatusNavigation { get; set; } = null!;

    [ForeignKey("UpdatedBy")]
    [InverseProperty("ServerUpdatedByNavigations")]
    public virtual User? UpdatedByNavigation { get; set; }
}
