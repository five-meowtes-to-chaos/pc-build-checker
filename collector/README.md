# collector

다나와 상품 페이지에서 가격을 하루 한 번 모읍니다. 지킬 규칙은 `danawa.py` 맨 위에 있습니다.

## 내 컴퓨터에서

```bash
py -3.13 collector/danawa.py 21694499        # 상품 1개
py -3.13 collector/collect.py 목록파일 1      # 목록을 3등분한 것 중 첫 번째
py -3.13 -m unittest discover collector      # 시험. 다나와에 접속하지 않음
```

## AWS에서

매일 04:00, 04:30, 05:00(한국 시간)에 Lambda가 목록을 3등분해 받고 S3에 저장합니다. 못 받은 상품이 있거나 멈추면 팀 Slack에 알립니다. DB에는 접속하지 않습니다.

모두 서울 리전(`ap-northeast-2`)에 만듭니다.

1. **S3 버킷**: 퍼블릭 액세스는 모두 차단. 맨 위에 `products.txt`를 올립니다. 한 줄에 상품번호 하나입니다.
2. **Lambda 함수**: Python 3.13. `collect.py`, `danawa.py`, `aws_handler.py`를 폴더 없이 zip 하나로 올립니다.

   | 설정 | 값 | 이유 |
   |---|---|---|
   | 핸들러 | `aws_handler.handler` | |
   | 제한 시간 | 30분 | 기본은 3초. 한 번에 약 92개 × 10초 |
   | 비동기 호출 > 재시도 | **0** | 기본은 오류가 나면 2번 더 실행함. 막혔을 때 다시 시도하지 않으려면 꺼야 함 |
   | 환경 변수 | `BUCKET`, `SLACK_WEBHOOK_URL` | Slack 주소는 비밀번호처럼 다룸. 레포나 채팅에 적지 않음 |

3. **Lambda 역할 권한**: 기본 로그 권한에 아래만 더합니다. `버킷이름`은 바꿔 넣습니다.

   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       { "Effect": "Allow", "Action": "s3:ListBucket", "Resource": "arn:aws:s3:::버킷이름" },
       { "Effect": "Allow", "Action": ["s3:GetObject", "s3:PutObject"], "Resource": "arn:aws:s3:::버킷이름/*" }
     ]
   }
   ```

4. **상품 1개로 시험**: Lambda 테스트에 `{"pcode": "21694499"}`를 넣고 실행합니다. Slack에 "성공 1"이 오면 다나와, S3, Slack이 모두 된 것입니다. **"접속을 거부함"이 오면 여기서 멈추고 PM에게 알립니다.** 예약은 걸지 않습니다.
5. **예약(EventBridge Scheduler)**: 3개를 만듭니다. 시간대는 `Asia/Seoul`, 유연한 기간은 끔, 재시도도 끔.

   | cron | 입력 |
   |---|---|
   | `cron(0 4 * * ? *)` | `{"batch": 1}` |
   | `cron(30 4 * * ? *)` | `{"batch": 2}` |
   | `cron(0 5 * * ? *)` | `{"batch": 3}` |

## Slack 알림이 오면

| 알림 | 할 일 |
|---|---|
| 상품 몇 개 실패 | 그 상품 페이지를 열어 품절인지, 없어졌는지 봅니다. 화면에는 마지막 가격이 날짜와 함께 나옵니다 |
| 5개 연속 실패 | 페이지 모양이 바뀌었을 수 있습니다. `danawa.py`를 고칩니다 |
| 접속을 거부함 | 다시 실행하지 않고 PM에게 알립니다. S3에 `blocked.txt`가 생겨 다음 실행부터 아무것도 받지 않습니다. 다시 받기로 정했을 때만 이 파일을 지웁니다 |
| 오류 | Lambda의 CloudWatch 로그를 봅니다 |

Lambda가 아예 실행되지 않으면 알림도 오지 않습니다. 이 확인은 모니터링(#38)에서 만듭니다.
