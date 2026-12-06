#!/bin/bash

/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-gateway.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-oauth.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-base.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-system.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-ai.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-im.sh
/bin/bash /home/jenkins/work/workspace/cherryim-cloud/src/main/bin/restart-cherryim-ws.sh