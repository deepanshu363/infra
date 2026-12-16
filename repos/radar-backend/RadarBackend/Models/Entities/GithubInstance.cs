using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("GithubInstance")]
public partial class GithubInstance
{
    [Key]
    public int Id { get; set; }

    [StringLength(10)]
    public string Name { get; set; } = null!;

    [StringLength(40)]
    public string Domain { get; set; } = null!;

    [StringLength(20)]
    public string SshCredentialId { get; set; } = null!;

    [StringLength(30)]
    public string TokenCredentialId { get; set; } = null!;

    [StringLength(30)]
    public string Username { get; set; } = null!;

    [StringLength(50)]
    public string Token { get; set; } = null!;

    [StringLength(100)]
    [Unicode(false)]
    public string Proxy { get; set; } = null!;

    [Column("API")]
    [StringLength(60)]
    public string Api { get; set; } = null!;

    public bool Active { get; set; }

    [StringLength(50)]
    public string CloneUrl { get; set; } = null!;

    public int PollingIntervalMinutes { get; set; }

    [InverseProperty("GithubInstance")]
    public virtual ICollection<BuildSystemJob> BuildSystemJobs { get; set; } = new List<BuildSystemJob>();

    [InverseProperty("GithubInstance")]
    public virtual ICollection<SourceCode> SourceCodes { get; set; } = new List<SourceCode>();
}
