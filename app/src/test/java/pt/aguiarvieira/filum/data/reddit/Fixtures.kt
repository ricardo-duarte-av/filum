package pt.aguiarvieira.filum.data.reddit

/** Hand-written, trimmed Reddit responses (shapes match https://oauth.reddit.com). */
object Fixtures {
    private const val NOW = 1_767_000_000

    val FEED = """
    {"kind":"Listing","data":{"after":"t3_after","before":null,"children":[
      {"kind":"t3","data":{"id":"a1","name":"t3_a1","subreddit":"androiddev","author":"alice",
        "title":"Self post","selftext":"Body text","score":10,"num_comments":2,
        "created_utc":${NOW - 7200}.0,"domain":"self.androiddev","is_self":true,"likes":true,
        "url":"https://www.reddit.com/r/androiddev/comments/a1/","permalink":"/r/androiddev/comments/a1/",
        "edited":false,"thumbnail":"self"}},
      {"kind":"t3","data":{"id":"a2","name":"t3_a2","subreddit":"pics","author":"bob","title":"Image",
        "score":5,"num_comments":0,"created_utc":${NOW - 60}.0,"domain":"i.redd.it","over_18":true,
        "post_hint":"image","likes":null,"edited":1767000000.0,
        "preview":{"enabled":true,"images":[{"source":{"url":"https://preview.redd.it/img.jpg","width":4000,"height":3000},
          "resolutions":[{"url":"https://preview.redd.it/img-640.jpg","width":640,"height":480},
                         {"url":"https://preview.redd.it/img-1080.jpg","width":1080,"height":810},
                         {"url":"https://preview.redd.it/img-2160.jpg","width":2160,"height":1620}]}]}}},
      {"kind":"t3","data":{"id":"a3","name":"t3_a3","subreddit":"pics","author":"carol","title":"Gallery",
        "score":1,"num_comments":0,"created_utc":${NOW}.0,"is_gallery":true,
        "gallery_data":{"items":[{"media_id":"g1","id":1},{"media_id":"g2","id":2}]},
        "media_metadata":{
          "g1":{"status":"valid","e":"Image","m":"image/jpg","s":{"x":1920,"y":1440,"u":"https://preview.redd.it/g1.jpg"},
                "p":[{"x":640,"y":480,"u":"https://preview.redd.it/g1-640.jpg"},{"x":1920,"y":1440,"u":"https://preview.redd.it/g1-1920.jpg"}]},
          "g2":{"status":"valid","e":"Image","m":"image/jpg","s":{"x":800,"y":800,"u":"https://preview.redd.it/g2.jpg"}}}}},
      {"kind":"t3","data":{"id":"a4","name":"t3_a4","subreddit":"aww","author":"dave","title":"Video",
        "score":-3,"num_comments":1,"created_utc":${NOW}.0,"is_video":true,"likes":false,"domain":"v.redd.it",
        "secure_media":{"reddit_video":{"hls_url":"https://v.redd.it/abc/HLSPlaylist.m3u8",
          "dash_url":"https://v.redd.it/abc/DASHPlaylist.mpd","fallback_url":"https://v.redd.it/abc/DASH_720.mp4",
          "width":720,"height":1280,"duration":12,"is_gif":false}},
        "preview":{"images":[{"source":{"url":"https://preview.redd.it/v.jpg","width":720,"height":1280},"resolutions":[]}]}}},
      {"kind":"t5","data":{"display_name":"ignored"}}
    ]}}
    """.trimIndent()

    val COMMENTS = """
    [
      {"kind":"Listing","data":{"children":[{"kind":"t3","data":{"id":"p1","name":"t3_p1","subreddit":"test",
        "author":"op","title":"Post","score":1,"num_comments":3,"created_utc":${NOW}.0}}]}},
      {"kind":"Listing","data":{"children":[
        {"kind":"t1","data":{"id":"c1","name":"t1_c1","author":"op","body":"first!","score":3,"depth":0,
          "is_submitter":true,"created_utc":${NOW}.0,"parent_id":"t3_p1",
          "replies":{"kind":"Listing","data":{"children":[
            {"kind":"t1","data":{"id":"c2","name":"t1_c2","author":"bob","body":"reply","score":1,"depth":1,
              "created_utc":${NOW}.0,"parent_id":"t1_c1","replies":""}},
            {"kind":"more","data":{"id":"_","name":"t1__","count":0,"depth":2,"parent_id":"t1_c2","children":[]}}
          ]}}}},
        {"kind":"more","data":{"id":"x1","name":"t1_x1","count":12,"depth":0,"parent_id":"t3_p1","children":["x1","x2"]}}
      ]}}
    ]
    """.trimIndent()
}
